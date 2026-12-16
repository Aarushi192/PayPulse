package paypulse.service;

import paypulse.exception.InvalidPinException;
import paypulse.exception.InvalidUPIException;
import paypulse.model.RegularUser;
import paypulse.model.User;
import paypulse.repository.UserRepository;
import paypulse.util.ValidationUtil;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Person A's service. All account rules live here, so the console menu and the Swing screens
 * both call the same methods. Users live in memory and, when a repository is given, every change
 * is also saved to MySQL. With no repository it runs in memory-only mode.
 */
public class UserService {

    private static final int MAX_RECENT_LOGINS = 5;
    private static final int MAX_REASON_LENGTH = 255;      // frozen_reason column size

    /** Comparator by balance (method reference style). */
    public static final Comparator<User> BY_BALANCE = Comparator.comparingDouble(User::getBalance);

    private final Map<String, User> users = new HashMap<>();        // upiId -> User
    private final Set<String> upiIds = new HashSet<>();             // fast duplicate check
    private final Deque<String> recentLogins = new ArrayDeque<>();  // newest first
    private final UserRepository repository;                        // null = memory-only

    public UserService() {
        this(null);
    }

    public UserService(UserRepository repository) {
        this.repository = repository;
    }

    public boolean isMemoryOnly() {
        return repository == null;
    }

    // ---------------- Startup ----------------
    /** Loads every user from MySQL into memory. Returns how many were loaded. */
    public synchronized int loadFromDatabase() {
        if (repository == null) {
            return 0;
        }
        try {
            int count = 0;
            for (User u : repository.findAll()) {
                if (register(u)) {
                    count++;
                }
            }
            return count;
        } catch (SQLException e) {
            throw new IllegalStateException("Could not load users from the database", e);
        }
    }

    // ---------------- Register / login ----------------
    /** Adds a ready-made user to memory only. Returns false if the UPI ID is taken. */
    public synchronized boolean register(User user) {
        if (!upiIds.add(user.getUpiId())) {
            return false;
        }
        users.put(user.getUpiId(), user);
        return true;
    }

    /** Validates raw input from a screen, then registers (and saves) a RegularUser. */
    public synchronized User registerNew(String upiId, String rawName, String rawPin)
            throws InvalidUPIException, InvalidPinException {
        ValidationUtil.AccountDetails d = ValidationUtil.validateAccount(upiId, rawName, rawPin);
        if (upiIds.contains(d.upiId())) {
            throw new InvalidUPIException("UPI ID already registered: " + d.upiId());
        }
        User user = new RegularUser(d.upiId(), d.name(), d.pin());
        register(user);
        saveNewOrRollback(user);
        return user;
    }

    /**
     * Checks the PIN. Failed attempts and the lock are saved even when login fails,
     * so a locked account stays locked after a restart.
     */
    public synchronized User login(String upiId, String pin)
            throws InvalidUPIException, InvalidPinException {
        User user = users.get(upiId);
        if (user == null) {
            throw new InvalidUPIException("No such user: " + upiId);
        }
        try {
            user.login(pin);                      // may throw InvalidPinException / AccountLockedException
        } finally {
            saveChanges(user);
        }
        recentLogins.remove(upiId);               // avoid duplicates
        recentLogins.addFirst(upiId);             // newest at the front
        if (recentLogins.size() > MAX_RECENT_LOGINS) {
            recentLogins.pollLast();              // drop the oldest
        }
        return user;
    }

    // ---------------- Account changes ----------------
    public synchronized void addMoney(User user, double amount) {
        user.deposit(amount);
        saveChanges(user);
    }

    /** Changes the display name. The old name comes back if the database save fails. */
    public synchronized User updateName(String upiId, String rawName) throws InvalidUPIException {
        User user = users.get(upiId);
        if (user == null) {
            throw new InvalidUPIException("No such user: " + upiId);
        }
        String newName = ValidationUtil.validateName(rawName);   // validate before changing anything
        String oldName = user.getName();
        user.setName(newName);
        try {
            saveChanges(user);
        } catch (IllegalStateException e) {
            user.setName(oldName);
            throw e;
        }
        return user;
    }

    // ---------------- Admin: freeze / unfreeze ----------------
    /**
     * Admin blocks an account: payments FROM it are refused (see Transaction.process).
     * Memory is changed first and saved to MySQL; if the save fails, the old state comes back.
     */
    public synchronized User freezeAccount(String upiId, String reason) throws InvalidUPIException {
        User user = findForAdmin(upiId);
        boolean wasFrozen = user.isFrozen();
        String oldReason = user.getFrozenReason();
        String why = (reason == null || reason.isBlank()) ? "Suspected fraud" : reason.trim();
        user.freeze(why.length() > MAX_REASON_LENGTH ? why.substring(0, MAX_REASON_LENGTH) : why);
        try {
            saveChanges(user);
        } catch (IllegalStateException e) {
            if (wasFrozen) {
                user.freeze(oldReason);
            } else {
                user.unfreeze();
            }
            throw e;
        }
        return user;
    }

    /** Admin lifts the freeze. Payments from the account work again. */
    public synchronized User unfreezeAccount(String upiId) throws InvalidUPIException {
        User user = findForAdmin(upiId);
        boolean wasFrozen = user.isFrozen();
        String oldReason = user.getFrozenReason();
        user.unfreeze();
        try {
            saveChanges(user);
        } catch (IllegalStateException e) {
            if (wasFrozen) {
                user.freeze(oldReason);
            }
            throw e;
        }
        return user;
    }

    public List<User> getFrozenAccounts() {
        return getAllUsers().stream()
                .filter(User::isFrozen)
                .collect(Collectors.toList());
    }

    private User findForAdmin(String upiId) throws InvalidUPIException {
        User user = users.get(upiId);
        if (user == null) {
            throw new InvalidUPIException("No such user: " + upiId);
        }
        return user;
    }

    /** Called by the DailyLimitReset thread. */
    public void resetAllDailyLimits() {
        for (User u : getAllUsers()) {
            u.resetDailySpent();
            saveChanges(u);
        }
    }

    /** Saves a user after Person B's transfer changed the balance. */
    public void saveUser(User user) {
        saveChanges(user);
    }

    public synchronized boolean addContact(String ownerUpi, String contactUpi) {
        User owner = users.get(ownerUpi);
        if (owner == null || ownerUpi.equals(contactUpi) || !upiIds.contains(contactUpi)) {
            return false;
        }
        owner.addContact(contactUpi);
        return true;
    }

    // ---------------- Lookups ----------------
    public synchronized User getUser(String upiId) {
        return users.get(upiId);
    }

    /** A copy, so callers (like the reset thread) never touch the live map. */
    public synchronized List<User> getAllUsers() {
        return new ArrayList<>(users.values());
    }

    public synchronized Set<String> getUpiIds() {
        return new HashSet<>(upiIds);
    }

    public synchronized List<String> getRecentLogins() {
        return new ArrayList<>(recentLogins);
    }

    // ---------------- Sorting (Comparable / Comparator) ----------------
    public synchronized List<User> getUsersSortedByName() {
        List<User> list = new ArrayList<>(users.values());
        Collections.sort(list);                   // uses User.compareTo
        return list;
    }

    public synchronized List<User> getUsersSortedByBalance() {
        List<User> list = new ArrayList<>(users.values());
        list.sort(BY_BALANCE.reversed());         // richest first
        return list;
    }

    public synchronized TreeSet<User> getUsersTreeSet() {
        return new TreeSet<>(users.values());     // sorted by name automatically
    }

    public synchronized User getRichest() {
        if (users.isEmpty()) {
            return null;
        }
        return Collections.max(users.values(), BY_BALANCE);
    }

    // ---------------- Streams ----------------
    public List<User> getRichestUsers(int n) {
        return getAllUsers().stream()
                .sorted(BY_BALANCE.reversed())
                .limit(n)
                .collect(Collectors.toList());
    }

    public List<User> getLockedAccounts() {
        return getAllUsers().stream()
                .filter(User::isLocked)
                .collect(Collectors.toList());
    }

    public double getTotalMoney() {
        return getAllUsers().stream()
                .mapToDouble(User::getBalance)
                .sum();
    }

    public List<String> getUserNames() {
        return getAllUsers().stream()
                .map(User::getName)
                .sorted(String::compareToIgnoreCase)
                .collect(Collectors.toList());
    }

    // ---------------- Cleanup with Iterator ----------------
    /** Removes users with zero balance who are not in the recent-logins deque. */
    public synchronized int removeInactiveUsers() {
        int removed = 0;
        Iterator<Map.Entry<String, User>> it = users.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, User> entry = it.next();
            User u = entry.getValue();
            if (u.getBalance() == 0 && !recentLogins.contains(entry.getKey())) {
                if (repository != null) {
                    try {
                        repository.delete(entry.getKey());
                    } catch (SQLException e) {
                        System.out.println("Could not delete " + entry.getKey()
                                + " from the database: " + e.getMessage());
                        continue;                 // keep the user, memory must match the database
                    }
                }
                it.remove();                      // safe removal while looping
                upiIds.remove(entry.getKey());
                removed++;
            }
        }
        return removed;
    }

    // ---------------- CSV import ----------------
    /** Reads a CSV file, adds (and saves) every valid user, and returns the full result. */
    public synchronized CsvUserImporter.ImportResult importFromFile(String path) throws IOException {
        CsvUserImporter.ImportResult result = CsvUserImporter.read(path, getUpiIds());
        int added = 0;
        for (User u : result.getValid().values()) {
            if (register(u)) {
                saveNewOrRollback(u);
                added++;
            }
        }
        result.setAdded(added);
        return result;
    }

    // ---------------- Database helpers ----------------
    private void saveNewOrRollback(User user) {
        if (repository == null) {
            return;
        }
        try {
            repository.save(user);
        } catch (SQLException e) {
            users.remove(user.getUpiId());        // keep memory and database consistent
            upiIds.remove(user.getUpiId());
            throw new IllegalStateException("Could not save user " + user.getUpiId(), e);
        }
    }

    private void saveChanges(User user) {
        if (repository == null) {
            return;
        }
        try {
            repository.update(user);
        } catch (SQLException e) {
            throw new IllegalStateException("Could not update user " + user.getUpiId(), e);
        }
    }
}
