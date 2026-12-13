package paypulse.ui;

import paypulse.exception.InsufficientBalanceException;
import paypulse.exception.InvalidPinException;
import paypulse.exception.InvalidUPIException;
import paypulse.model.User;
import paypulse.service.UserService;
import paypulse.util.ValidationUtil;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;

/**
 * Documented test cases for account management (Lecture 56).
 * Run it: it prints the table and writes docs/account_test_cases.md for your report.
 */
public class AccountTestSuite {

    private static final List<String[]> rows = new ArrayList<>();
    private static int passed = 0;

    public static void main(String[] args) throws IOException {
        // ---------- Registration ----------
        check(1, "Register a valid user", "Normal", "ravi@upi / ravi kumar / 1234",
                "REGISTERED Ravi Kumar, balance 0.00", () -> {
                    User u = service().registerNew("ravi@upi", "ravi kumar", "1234");
                    return "REGISTERED " + u.getName() + ", balance " + money(u.getBalance());
                });

        check(2, "Duplicate UPI ID is rejected", "Failure", "ravi@upi registered twice",
                "InvalidUPIException", () -> {
                    UserService s = service();
                    s.registerNew("ravi@upi", "Ravi Kumar", "1234");
                    s.registerNew("ravi@upi", "Another Ravi", "4321");
                    return "REGISTERED";
                });

        check(3, "UPI ID without '@' is rejected", "Failure", "ravi",
                "InvalidUPIException", () -> {
                    service().registerNew("ravi", "Ravi", "1234");
                    return "REGISTERED";
                });

        check(4, "UPI handle with exactly 3 characters is accepted", "Boundary", "abc@upi",
                "REGISTERED abc@upi", () -> {
                    User u = service().registerNew("abc@upi", "Abc Test", "1234");
                    return "REGISTERED " + u.getUpiId();
                });

        check(5, "Name containing digits is rejected", "Failure", "name = Ravi123",
                "IllegalArgumentException", () -> {
                    service().registerNew("ravi@upi", "Ravi123", "1234");
                    return "REGISTERED";
                });

        check(6, "PIN with 3 digits is rejected", "Boundary", "pin = 123",
                "InvalidPinException", () -> {
                    service().registerNew("ravi@upi", "Ravi Kumar", "123");
                    return "REGISTERED";
                });

        // ---------- Login and locking ----------
        check(7, "Login with the correct PIN", "Normal", "ravi@upi / 1234",
                "LOGIN OK Ravi Kumar", () -> {
                    UserService s = serviceWithRavi();
                    return "LOGIN OK " + s.login("ravi@upi", "1234").getName();
                });

        check(8, "Three wrong PINs lock the account", "Failure", "ravi@upi / 0000 three times",
                "AccountLockedException", () -> {
                    UserService s = serviceWithRavi();
                    for (int i = 1; i <= 3; i++) {
                        try {
                            s.login("ravi@upi", "0000");
                        } catch (InvalidPinException e) {
                            // attempts 1 and 2 only warn; attempt 3 throws AccountLockedException
                        }
                    }
                    return "NOT LOCKED";
                });

        check(9, "Locked account rejects even the correct PIN", "Failure", "locked ravi@upi / 1234",
                "AccountLockedException", () -> {
                    UserService s = serviceWithRavi();
                    s.getUser("ravi@upi").lock();
                    s.login("ravi@upi", "1234");
                    return "LOGIN OK";
                });

        // ---------- Balance checks ----------
        check(10, "Add money increases the balance", "Normal", "add 500.50",
                "Balance 500.50", () -> {
                    UserService s = serviceWithRavi();
                    User u = s.getUser("ravi@upi");
                    s.addMoney(u, ValidationUtil.parseAmount("500.50"));
                    return "Balance " + money(u.getBalance());
                });

        check(11, "Withdraw exactly the full balance", "Boundary", "balance 500, withdraw 500",
                "Balance 0.00", () -> {
                    User u = serviceWithRavi().getUser("ravi@upi");
                    u.deposit(500);
                    u.withdraw(500);
                    return "Balance " + money(u.getBalance());
                });

        check(12, "Withdraw more than the balance", "Failure", "balance 100, withdraw 100.01",
                InsufficientBalanceException.class.getSimpleName(), () -> {
                    User u = serviceWithRavi().getUser("ravi@upi");
                    u.deposit(100);
                    u.withdraw(100.01);
                    return "WITHDRAWN";
                });

        // ---------- Account update ----------
        check(13, "Update the name (cleaned and saved)", "Normal", "new name = '  sITA ram '",
                "Name Sita Ram", () -> {
                    UserService s = serviceWithRavi();
                    return "Name " + s.updateName("ravi@upi", "  sITA ram ").getName();
                });

        printAndSave();
    }

    // ---------- Helpers ----------
    private static UserService service() {
        return new UserService();                          // memory-only: no database needed
    }

    private static UserService serviceWithRavi() throws InvalidUPIException, InvalidPinException {
        UserService s = service();
        s.registerNew("ravi@upi", "Ravi Kumar", "1234");
        return s;
    }

    private static String money(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static void check(int no, String what, String type, String input,
                              String expected, Callable<String> action) {
        String actual;
        try {
            actual = action.call();
        } catch (Exception e) {
            actual = e.getClass().getSimpleName();
        }
        boolean ok = expected.equals(actual);
        if (ok) {
            passed++;
        }
        rows.add(new String[]{String.valueOf(no), what, type, input, expected, actual, ok ? "PASS" : "FAIL"});
    }

    private static void printAndSave() throws IOException {
        System.out.println("=== Person A: Account Management Test Cases ===");
        System.out.printf("%-3s %-46s %-9s %-28s %-34s %-34s %s%n",
                "No", "What it checks", "Type", "Input", "Expected", "Actual", "Result");
        System.out.println("-".repeat(170));
        for (String[] r : rows) {
            System.out.printf("%-3s %-46s %-9s %-28s %-34s %-34s %s%n", (Object[]) r);
        }
        System.out.println("-".repeat(170));
        System.out.println("Passed " + passed + " of " + rows.size());

        Files.createDirectories(Path.of("docs"));
        Path file = Path.of("docs", "account_test_cases.md");
        try (BufferedWriter w = Files.newBufferedWriter(file)) {
            w.write("# Account Management Test Cases\n\n");
            w.write("| No | What it checks | Type | Input | Expected result | Actual result | Pass/Fail |\n");
            w.write("|---|---|---|---|---|---|---|\n");
            for (String[] r : rows) {
                w.write("| " + String.join(" | ", r) + " |\n");
            }
            w.write("\nResult: " + passed + " of " + rows.size() + " passed.\n");
        }
        System.out.println("Saved " + file.toAbsolutePath());
    }
}