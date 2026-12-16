package paypulse.ui;

import paypulse.exception.AccountFrozenException;
import paypulse.model.FraudFlag;
import paypulse.model.P2PTransaction;
import paypulse.model.ReviewStatus;
import paypulse.model.Transaction;
import paypulse.model.User;
import paypulse.repository.FraudFlagRepository;
import paypulse.repository.UserRepository;
import paypulse.service.FlagReviewService;
import paypulse.service.UserService;
import paypulse.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Person C: checks "freeze account" and "review flag" against MySQL (needs the demo users from seed.sql).
 * Run it, take a screenshot of the PASS lines. It cleans up the rows it creates.
 */
public class FreezeReviewTests {

    private static final int TEST_TXN_ID = 900001;
    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) {
            passed++;
        } else {
            failed++;
        }
    }

    public static void main(String[] args) {
        UserService service = new UserService(new UserRepository());
        try {
            service.loadFromDatabase();
        } catch (IllegalStateException e) {
            System.out.println("MySQL is not available: " + e.getMessage());
            return;
        }
        User ravi = service.getUser("ravi@upi");
        User sita = service.getUser("sita@upi");
        if (ravi == null || sita == null) {
            System.out.println("Run sql/seed.sql first (needs ravi@upi and sita@upi).");
            return;
        }
        try {
            freezeTests(service, ravi, sita);
            reviewTests();
        } catch (Exception e) {
            check("unexpected error: " + e, false);
        } finally {
            cleanUp(service);
        }
        System.out.println("\nPassed: " + passed + "  Failed: " + failed);
    }

    private static void freezeTests(UserService service, User ravi, User sita) throws Exception {
        UserRepository repo = new UserRepository();

        service.freezeAccount("ravi@upi", "Test: suspected fraud");
        User stored = repo.findById("ravi@upi").orElseThrow();
        check("1. freeze is saved in the users table", stored.isFrozen()
                && stored.getFrozenReason().equals("Test: suspected fraud"));

        UserService restarted = new UserService(repo);                 // like restarting the program
        restarted.loadFromDatabase();
        check("2. frozen state survives a restart", restarted.getUser("ravi@upi").isFrozen());

        Transaction t = new P2PTransaction("ravi@upi", "sita@upi", 100);
        boolean refused = false;
        try {
            t.process(ravi, sita);
        } catch (AccountFrozenException e) {
            refused = true;
        }
        check("3. payment from the frozen account is refused (status FAILED)",
                refused && t.getStatus().name().equals("FAILED"));

        service.unfreezeAccount("ravi@upi");
        check("4. unfreeze is saved in the users table", !repo.findById("ravi@upi").orElseThrow().isFrozen());
    }

    private static void reviewTests() throws Exception {
        FraudFlagRepository repo = new FraudFlagRepository();
        FlagReviewService reviews = new FlagReviewService(repo);

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "INSERT INTO transactions (id, sender_upi, receiver_upi, amount, fee, note, txn_type, status, created_at) "
                             + "VALUES (?, 'ravi@upi', 'sita@upi', 15000, 0, 'review test', 'P2P', 'SUCCESS', NOW())")) {
            ps.setInt(1, TEST_TXN_ID);
            ps.executeUpdate();
        }
        FraudFlag flag = new FraudFlag(TEST_TXN_ID, "ravi@upi", "Large amount", FraudFlag.HIGH);
        repo.save(flag);

        check("5. a new flag starts as PENDING",
                repo.findById(flag.getId()).orElseThrow().getReviewStatus() == ReviewStatus.PENDING);

        reviews.review(flag.getId(), ReviewStatus.CONFIRMED_FRAUD, "Customer did not make this payment");
        FraudFlag saved = repo.findById(flag.getId()).orElseThrow();
        check("6. review (status + note) is saved with JDBC UPDATE",
                saved.getReviewStatus() == ReviewStatus.CONFIRMED_FRAUD
                        && saved.getReviewNote().equals("Customer did not make this payment"));

        check("7. findByReviewStatus returns the flag",
                repo.findByReviewStatus(ReviewStatus.CONFIRMED_FRAUD).stream()
                        .anyMatch(f -> f.getId() == flag.getId()));

        reviews.review(flag.getId(), ReviewStatus.FALSE_ALARM, "Checked again: it was the owner");
        check("8. an admin can change the decision",
                repo.findById(flag.getId()).orElseThrow().getReviewStatus() == ReviewStatus.FALSE_ALARM);

        check("9. GROUP BY review status counts it",
                repo.flagCountPerReviewStatus().get(ReviewStatus.FALSE_ALARM) >= 1);

        boolean rejected = false;
        try {
            reviews.review(999_999, ReviewStatus.FALSE_ALARM, "no such flag");
        } catch (IllegalArgumentException e) {
            rejected = true;
        }
        check("10. reviewing an unknown flag id is rejected", rejected);
    }

    /** Leaves the demo data as it was. */
    private static void cleanUp(UserService service) {
        try {
            service.unfreezeAccount("ravi@upi");
        } catch (Exception ignored) { /* nothing to undo */ }
        try (Connection con = DBConnection.getConnection()) {
            run(con, "DELETE FROM fraud_flags WHERE transaction_id = " + TEST_TXN_ID);
            run(con, "DELETE FROM transactions WHERE id = " + TEST_TXN_ID);
        } catch (SQLException e) {
            System.out.println("Clean-up problem: " + e.getMessage());
        }
    }

    private static void run(Connection con, String sql) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.executeUpdate();
        }
    }
}
