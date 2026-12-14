package paypulse.ui;

import paypulse.model.P2PTransaction;
import paypulse.model.RegularUser;
import paypulse.model.SavingsTransfer;
import paypulse.model.User;
import paypulse.repository.TransactionRepository;
import paypulse.service.HistoryService;
import paypulse.service.MonthlySpendTable;
import paypulse.service.PaymentProcessor;
import paypulse.service.PaymentResult;
import paypulse.service.UserService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * Person B: test cases for the savings wallet. Input, expected result, actual result.
 * Cases 1-8 need no database. Case 9 needs MySQL and is skipped (not failed) when it is not running.
 */
public class SavingsTests {

    private static int passed = 0, failed = 0, skipped = 0;

    public static void main(String[] args) {
        UserService service = new UserService();                       // memory-only
        service.register(new RegularUser("ravi@upi", "Ravi", "1234", 1000));
        service.register(new RegularUser("priya@upi", "Priya", "4321", 0));
        User ravi = service.getUser("ravi@upi");
        HistoryService history = new HistoryService();
        PaymentProcessor processor = new PaymentProcessor(service, ravi, history,
                new MonthlySpendTable(List.of("ravi@upi", "priya@upi")));

        System.out.println("=== Person B: Savings Wallet Test Cases ===");
        System.out.printf("%-3s %-30s %-28s %-28s %s%n", "No", "Test", "Expected", "Actual", "Result");
        System.out.println("-".repeat(100));

        check(1, "Add 300 to savings", "bal 700, savings 300", () -> {
            processor.executeSavings(new SavingsTransfer("ravi@upi", 300, true));
            return String.format("bal %.0f, savings %.0f", ravi.getBalance(), ravi.getSavings());
        });

        check(2, "Withdraw 100 back", "bal 800, savings 200", () -> {
            processor.executeSavings(new SavingsTransfer("ravi@upi", 100, false));
            return String.format("bal %.0f, savings %.0f", ravi.getBalance(), ravi.getSavings());
        });

        check(3, "Cannot save more than balance", "FAILED, nothing moved", () -> {
            PaymentResult r = processor.executeSavings(new SavingsTransfer("ravi@upi", 5000, true));
            return r.transaction().getStatus() + (ravi.getBalance() == 800 && ravi.getSavings() == 200
                    ? ", nothing moved" : ", MONEY MOVED");
        });

        check(4, "Cannot withdraw more than saved", "FAILED, nothing moved", () -> {
            PaymentResult r = processor.executeSavings(new SavingsTransfer("ravi@upi", 500, false));
            return r.transaction().getStatus() + (ravi.getBalance() == 800 && ravi.getSavings() == 200
                    ? ", nothing moved" : ", MONEY MOVED");
        });

        check(5, "Savings cannot be spent", "InsufficientBalanceException", () -> {
            // balance is 800 and savings 200: a payment of 900 must fail even though total money is 1000
            new P2PTransaction("ravi@upi", "priya@upi", 900).process(ravi, service.getUser("priya@upi"));
            return "paid";
        });

        check(6, "Invalid amount is refused", "FAILED", () -> {
            PaymentResult r = processor.executeSavings(new SavingsTransfer("ravi@upi", -5, true));
            return r.transaction().getStatus().name();
        });

        check(7, "Saving is not spending", "daily spent 0", () -> {
            // a saving move must not use up the daily sending limit
            ravi.resetDailySpent();
            processor.executeSavings(new SavingsTransfer("ravi@upi", 50, true));
            return String.format("daily spent %.0f", ravi.getDailySpent());
        });

        check(8, "History keeps them apart", "sentBy 0, recent receivers 0", () -> {
            return "sentBy " + history.sentBy("ravi@upi").size()
                    + ", recent receivers " + history.recentReceivers(5).size();
        });

        checkDb(9, "Saved in MySQL, comes back");

        System.out.println("-".repeat(100));
        System.out.println("Passed " + passed + ", failed " + failed + ", skipped " + skipped
                + " of " + (passed + failed + skipped));
    }

    private static void check(int no, String name, String expected, Callable<String> action) {
        String actual;
        try {
            actual = action.call();
        } catch (Exception e) {
            actual = e.getClass().getSimpleName();
        }
        boolean ok = expected.equals(actual);
        if (ok) { passed++; } else { failed++; }
        System.out.printf("%-3d %-30s %-28s %-28s %s%n", no, name, expected, actual, ok ? "PASS" : "FAIL");
    }

    /** Needs a running MySQL with the PayPulse tables; skipped when it cannot connect. */
    private static void checkDb(int no, String name) {
        TransactionRepository repo = new TransactionRepository();
        try {
            repo.ensureSavingsTable();
        } catch (Exception e) {
            skipped++;
            System.out.printf("%-3d %-30s %-28s %-28s %s%n", no, name, "(needs MySQL)", "not connected", "SKIP");
            return;
        }
        String upi = "svtest" + System.currentTimeMillis() % 100000 + "@upi";
        String expected = "saved 250.00, 1 move(s) back";
        String actual;
        try {
            paypulse.repository.UserRepository users = new paypulse.repository.UserRepository();
            UserService service = new UserService(users);              // connected to MySQL (not memory-only)
            User u = new RegularUser(upi, "Saver", "1234", 1000);
            users.save(u);
            service.register(u);
            PaymentProcessor p = new PaymentProcessor(service, u, new HistoryService(),
                    new MonthlySpendTable(new ArrayList<>(List.of(upi))));
            p.executeSavings(new SavingsTransfer(upi, 250, true));
            double fromDb = repo.loadSavings(upi);
            int moves = repo.findByUser(upi).size();
            actual = String.format("saved %.2f, %d move(s) back", fromDb, moves);
            cleanup(upi);
        } catch (Exception e) {
            actual = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        boolean ok = expected.equals(actual);
        if (ok) { passed++; } else { failed++; }
        System.out.printf("%-3d %-30s %-28s %-28s %s%n", no, name, expected, actual, ok ? "PASS" : "FAIL");
    }

    private static void cleanup(String upi) throws Exception {
        try (java.sql.Connection con = paypulse.util.DBConnection.getConnection();
             java.sql.Statement st = con.createStatement()) {
            st.executeUpdate("DELETE FROM transactions WHERE sender_upi = '" + upi + "'");
            st.executeUpdate("DELETE FROM savings WHERE upi_id = '" + upi + "'");
            st.executeUpdate("DELETE FROM users WHERE upi_id = '" + upi + "'");
        }
    }
}
