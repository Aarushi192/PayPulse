package paypulse.ui;

import paypulse.exception.AccountLockedException;
import paypulse.exception.InvalidPinException;
import paypulse.exception.InvalidUPIException;
import paypulse.model.User;
import paypulse.service.AccountReports;
import paypulse.service.UserService;
import paypulse.util.ValidationUtil;

import java.io.IOException;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Console menus for Person A.
 */
public class AccountMenu {

    private final UserService service;
    private final Scanner sc;

    public AccountMenu(UserService service, Scanner sc) {
        this.service = service;
        this.sc = sc;
    }

    // ---------------- Main menu ----------------
    public void run() {
        try {
            while (true) {
                System.out.println("\n=== PayPulse: Accounts ===");
                System.out.println("1. Register");
                System.out.println("2. Login");
                System.out.println("3. Import users from CSV");
                System.out.println("4. Reports");
                System.out.println("5. Exit");

                switch (ask("Choose: ")) {
                    case "1" -> register();
                    case "2" -> login();
                    case "3" -> importCsv();
                    case "4" -> System.out.println(
                            "\n--- Reports ---\n" + AccountReports.build(service));
                    case "5" -> {
                        System.out.println("Goodbye!");
                        return;
                    }
                    default -> System.out.println("Please enter a number from 1 to 5.");
                }
            }
        } catch (NoSuchElementException e) {
            System.out.println("\nInput closed. Goodbye!");
        }
    }

    // ---------------- Register ----------------
    private void register() {
        System.out.println("\n--- Register ---");

        while (true) {
            try {
                String upi = ask("UPI ID (e.g. ravi@upi): ");
                String name = ask("Full name: ");
                String pin = ask("Choose a 4-digit PIN: ");

                User user = service.registerNew(upi, name, pin);

                System.out.println("Registered " + user.getName()
                        + " as " + user.getMaskedUpi());
                return;

            } catch (InvalidUPIException | InvalidPinException
                     | IllegalArgumentException e) {

                System.out.println("Invalid input: " + e.getMessage());

                if (!ask("Try again? (y/n): ").equalsIgnoreCase("y")) {
                    return;
                }

            } catch (IllegalStateException e) {
                System.out.println("Database problem: " + e.getMessage());
                return;
            }
        }
    }

    // ---------------- Login ----------------
    private void login() {
        System.out.println("\n--- Login ---");

        try {
            String upi = ask("UPI ID: ");
            String pin = ValidationUtil.parsePin(ask("PIN: "));

            User user = service.login(upi, pin);

            System.out.println("Login successful. Welcome, "
                    + user.getName() + "!");

            accountMenu(user);

        } catch (InvalidUPIException | InvalidPinException e) {
            System.out.println("Login failed: " + e.getMessage());

        } catch (AccountLockedException e) {
            System.out.println("LOCKED: " + e.getMessage());

        } catch (IllegalStateException e) {
            System.out.println("Database problem: " + e.getMessage());
        }
    }

    // ---------------- After login ----------------
    private void accountMenu(User user) {

        while (true) {
            System.out.println("\n--- My Account (" + user.getMaskedUpi() + ") ---");

            System.out.println("1. Account details");
            System.out.println("2. Add money");
            System.out.println("3. Add contact");
            System.out.println("4. View contacts");
            System.out.println("5. Change name");
            System.out.println("6. Change PIN");
            System.out.println("7. Logout");

            switch (ask("Choose: ")) {

                case "1" -> showDetails(user);

                case "2" -> addMoney(user);

                case "3" -> addContact(user);

                case "4" -> System.out.println(
                        "Contacts: " + user.getContacts());

                case "5" -> changeName(user);

                case "6" -> {
                    changePin(user);

                    if (user.isLocked()) {
                        System.out.println(
                                "You have been logged out because the account is locked.");
                        return;
                    }
                }

                case "7" -> {
                    System.out.println("Logged out.");
                    return;
                }

                default -> System.out.println(
                        "Please enter a number from 1 to 7.");
            }
        }
    }

    // ---------------- Account details ----------------
    private void showDetails(User user) {
        System.out.println("UPI ID      : " + user.getMaskedUpi());
        System.out.println("Name        : " + user.getName());
        System.out.println("Account type: " + user.getUserType());

        System.out.printf("Balance     : %.2f%n", user.getBalance());
        System.out.printf("Spent today : %.2f of %.2f%n",
                user.getDailySpent(), user.getDailyLimit());

        System.out.println("Locked      : " + user.isLocked());
    }

    // ---------------- Add money ----------------
    private void addMoney(User user) {
        try {
            double amount = ValidationUtil.parseAmount(
                    ask("Amount to add: "));

            service.addMoney(user, amount);

            System.out.printf("Added %.2f. New balance: %.2f%n",
                    amount, user.getBalance());

        } catch (IllegalArgumentException e) {
            System.out.println("Invalid amount: " + e.getMessage());

        } catch (IllegalStateException e) {
            System.out.println("Database problem: " + e.getMessage());
        }
    }

    // ---------------- Add contact ----------------
    private void addContact(User user) {

        if (service.addContact(
                user.getUpiId(),
                ask("Contact's UPI ID: "))) {

            System.out.println("Contact saved.");

        } else {
            System.out.println(
                    "Could not add: that UPI ID is not registered (or it is your own).");
        }
    }

    // ---------------- Change name ----------------
    private void changeName(User user) {
        try {
            service.updateName(
                    user.getUpiId(),
                    ask("New name: "));

            System.out.println("Name updated to " + user.getName());

        } catch (InvalidUPIException | IllegalArgumentException e) {
            System.out.println("Invalid name: " + e.getMessage());

        } catch (IllegalStateException e) {
            System.out.println("Database problem: " + e.getMessage());
        }
    }

    // ---------------- Change PIN ----------------
    private void changePin(User user) {

        System.out.println("\n--- Change PIN ---");

        try {
            String oldPin = ask("Current PIN: ");
            String newPin = ask("New 4-digit PIN: ");
            String confirm = ask("Repeat new PIN: ");

            service.changePin(
                    user.getUpiId(),
                    oldPin,
                    newPin,
                    confirm
            );

            System.out.println("PIN changed successfully.");

        } catch (InvalidUPIException | InvalidPinException e) {
            System.out.println("PIN not changed: " + e.getMessage());

        } catch (AccountLockedException e) {
            System.out.println("LOCKED: " + e.getMessage());

        } catch (IllegalStateException e) {
            System.out.println("Database problem: " + e.getMessage());
        }
    }

    // ---------------- CSV import ----------------
    private void importCsv() {
        System.out.println("\n--- Import users from CSV ---");

        String path = ask("CSV file path (press Enter for users.csv): ");

        if (path.isEmpty()) {
            path = "users.csv";
        }

        try {
            System.out.print(service.importFromFile(path).getSummary());

        } catch (IOException e) {
            System.out.println(
                    "Could not read file '" + path + "': " + e.getMessage());

        } catch (IllegalStateException e) {
            System.out.println("Database problem: " + e.getMessage());
        }
    }

    // ---------------- Input helper ----------------
    private String ask(String prompt) {
        System.out.print(prompt);
        return sc.nextLine().trim();
    }
}