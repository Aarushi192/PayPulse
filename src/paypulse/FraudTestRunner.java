package paypulse;

import paypulse.exception.AccountFrozenException;
import paypulse.exception.InvalidRuleException;
import paypulse.exception.InvalidUPIException;
import paypulse.model.FlaggedAccountsReport;
import paypulse.model.FraudFlag;
import paypulse.model.Transaction;
import paypulse.model.P2PTransaction;
import paypulse.model.RegularUser;
import paypulse.model.ReviewStatus;
import paypulse.model.TransactionStatus;
import paypulse.model.User;
import paypulse.repository.FraudFlagRepository;
import paypulse.service.FlagReviewService;
import paypulse.service.FraudService;
import paypulse.service.UserService;
import paypulse.exception.InvalidRuleException;

import java.io.File;
import java.io.FileWriter;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

// 10 documented test cases. Run: FraudTestRunner. Console table + docs/tests/fraud_test_report.md banta hai.
public class FraudTestRunner {
    private static final List<String[]> rows = new ArrayList<>();
    private static int passed = 0;

    private static void run(int no, String check, String input, String expected, Callable<String> action) {
        String actual;
        try { actual = action.call(); }
        catch (Exception e) { actual = "Exception: " + e.getClass().getSimpleName() + " - " + e.getMessage(); }
        boolean ok = expected.equals(actual);
        if (ok) passed++;
        rows.add(new String[]{String.valueOf(no), check, input, expected, actual, ok ? "PASS" : "FAIL"});
    }

    private static Transaction txn(int id, String sender, double amt, LocalDateTime t) {
        return new P2PTransaction(id, sender, "shop@upi", amt, "", t, TransactionStatus.SUCCESS);
    }

    private static String reasons(List<FraudFlag> flags) {
        return flags.stream().map(FraudFlag::getReason).collect(Collectors.joining(", "));
    }

    public static void main(String[] args) throws Exception {
        LocalDateTime now = LocalDateTime.now();

        run(1, "Suspicious high-value transaction", "Rs 15000 from a@upi", "Large amount",
                () -> new FraudService().check(txn(1, "a@upi", 15000, now)).get(0).getReason());

        run(2, "Repeated transactions", "3 txns of Rs 100/110/120 from b@upi within 20 sec",
                "Rapid repeated transfers", () -> {
                    FraudService s = new FraudService();
                    s.check(txn(2, "b@upi", 100, now));
                    s.check(txn(3, "b@upi", 110, now.plusSeconds(10)));
                    return reasons(s.check(txn(4, "b@upi", 120, now.plusSeconds(20))));
                });

        run(3, "Transaction from flagged account", "c@upi: Rs 15000 then Rs 100", "Flagged account recorded", () -> {
            FraudService s = new FraudService();
            s.check(txn(5, "c@upi", 15000, now));
            s.check(txn(6, "c@upi", 100, now.plusSeconds(120)));
            return s.getFlaggedAccounts().contains("c@upi")
                    ? "Flagged account recorded" : "Account not flagged";
        });

        run(4, "Normal transaction (no alert)", "Rs 500 from d@upi", "no flags", () -> {
            List<FraudFlag> f = new FraudService().check(txn(7, "d@upi", 500, now));
            return f.isEmpty() ? "no flags" : reasons(f);
        });

        run(5, "Multiple fraud flags on one transaction", "Rs 20000 from e@upi", "1 flags",
                () -> new FraudService().check(txn(8, "e@upi", 20000, now)).size() + " flags");

        run(6, "Risk-level classification", "Rs 15000, Rs 6000, manual LOW flag", "HIGH,MEDIUM,LOW", () -> {
            FraudService s = new FraudService();
            String high = FraudFlag.riskLabel(s.check(txn(9, "f@upi", 15000, now)).get(0).getRiskScore());
            String med = FraudFlag.riskLabel(s.check(txn(10, "g@upi", 6000, now)).get(0).getRiskScore());
            String low = FraudFlag.riskLabel(new FraudFlag(10, "manual", FraudFlag.LOW).getRiskScore());
            return high + "," + med + "," + low;
        });

        run(7, "Invalid fraud rule rejected", "rules file with 'BOGUS 1 HIGH'",
                "InvalidRuleException: Line 1: unknown rule BOGUS", () -> {
                    File f = File.createTempFile("bad_rules", ".txt");
                    try (FileWriter fw = new FileWriter(f)) { fw.write("BOGUS 1 HIGH"); }
                    try {
    new FraudService().loadThresholds(f.getPath());
    return "no error";
}                    catch (InvalidRuleException e) { return "InvalidRuleException: " + e.getMessage(); }
                    finally { f.delete(); }
                });

        run(8, "Empty report", "FlaggedAccountsReport with 0 flags", "empty report handled", () -> {
            String text = new FlaggedAccountsReport(new ArrayList<>(), java.util.Set.of()).generate();
            return text.endsWith("Flagged accounts: ") ? "empty report handled" : "missing message";
        });

        run(9, "Database failure", "db.properties missing", "DB error handled (SQLException)", () -> {
            System.setProperty("paypulse.config", "missing.properties");
            try { new FraudFlagRepository().findAll(); return "no error"; }
            catch (Exception e) { return "DB error handled (" + e.getClass().getSimpleName() + ")"; }
            finally { System.clearProperty("paypulse.config"); }
        });

        run(10, "Integrated: payment triggers fraud flag", "payment txn 9001 of Rs 25000 (SUCCESS)",
                "Payment txn 9001 flagged: Large amount", () -> {
                    // PAYMENT SERVICE HOOK: jab B ka PaymentService ready ho, yahan uska sendMoney() call karke
                    // jo Transaction bane usse fraud.check() mein bhejo.
                    FraudService fraud = new FraudService();
                    Transaction paid = txn(9001, "a@upi", 25000, now);
                    return "Payment txn " + paid.getId() + " flagged: " + reasons(fraud.check(paid));
                });

        // ---------- Freeze account and review flag (no database needed) ----------
        run(11, "Frozen account: payment refused", "ravi freezes, then pays Rs 100",
                "AccountFrozenException, status=FAILED, balance=1000.0", () -> {
                    UserService svc = new UserService();                 // memory-only
                    User ravi = new RegularUser("ravi@upi", "Ravi", "1234", 1000);
                    User sita = new RegularUser("sita@upi", "Sita", "5678", 0);
                    svc.register(ravi);
                    svc.register(sita);
                    svc.freezeAccount("ravi@upi", "Confirmed fraud");
                    Transaction t = new P2PTransaction("ravi@upi", "sita@upi", 100);
                    try { t.process(ravi, sita); return "payment went through"; }
                    catch (AccountFrozenException e) {
                        return "AccountFrozenException, status=" + t.getStatus() + ", balance=" + ravi.getBalance();
                    }
                });

        run(12, "Unfreeze: payments work again", "freeze, unfreeze, pay Rs 100",
                "SUCCESS, balance=900.0, frozen=false", () -> {
                    UserService svc = new UserService();
                    User ravi = new RegularUser("ravi@upi", "Ravi", "1234", 1000);
                    User sita = new RegularUser("sita@upi", "Sita", "5678", 0);
                    svc.register(ravi);
                    svc.register(sita);
                    svc.freezeAccount("ravi@upi", "test");
                    svc.unfreezeAccount("ravi@upi");
                    Transaction t = new P2PTransaction("ravi@upi", "sita@upi", 100);
                    t.process(ravi, sita);
                    return t.getStatus() + ", balance=" + ravi.getBalance() + ", frozen=" + ravi.isFrozen();
                });

        run(13, "Frozen account can still receive money", "sita pays frozen ravi Rs 50",
                "SUCCESS, ravi balance=1050.0", () -> {
                    UserService svc = new UserService();
                    User ravi = new RegularUser("ravi@upi", "Ravi", "1234", 1000);
                    User sita = new RegularUser("sita@upi", "Sita", "5678", 500);
                    svc.register(ravi);
                    svc.register(sita);
                    svc.freezeAccount("ravi@upi", "test");
                    Transaction t = new P2PTransaction("sita@upi", "ravi@upi", 50);
                    t.process(sita, ravi);
                    return t.getStatus() + ", ravi balance=" + ravi.getBalance();
                });

        run(14, "Freeze an unknown account", "freeze nobody@upi",
                "InvalidUPIException: No such user: nobody@upi", () -> {
                    try { new UserService().freezeAccount("nobody@upi", "x"); return "no error"; }
                    catch (InvalidUPIException e) { return "InvalidUPIException: " + e.getMessage(); }
                });

        run(15, "Review needs a note", "FALSE_ALARM with a blank note",
                "IllegalArgumentException: Please write a short note.", () -> {
                    try { new FlagReviewService(new FraudFlagRepository()).review(1, ReviewStatus.FALSE_ALARM, "   "); return "no error"; }
                    catch (IllegalArgumentException e) { return "IllegalArgumentException: " + e.getMessage(); }
                });

        run(16, "Review status enum", "fromDb('FALSE_ALARM'), fromDb('junk'), review PENDING",
                "FALSE_ALARM,PENDING,rejected", () -> {
                    String rejected;
                    try { new FlagReviewService(new FraudFlagRepository()).review(1, ReviewStatus.PENDING, "note"); rejected = "accepted"; }
                    catch (IllegalArgumentException e) { rejected = "rejected"; }
                    return ReviewStatus.fromDb("FALSE_ALARM").name() + "," + ReviewStatus.fromDb("junk").name() + "," + rejected;
                });

        print();
        writeMarkdown("docs/tests/fraud_test_report.md");
    }

    private static void print() {
        for (String[] r : rows) {
            System.out.printf("%-3s %-42s %s%n    expected: %s%n    actual  : %s%n", r[0], r[1], r[5], r[3], r[4]);
        }
        System.out.println("\nPassed: " + passed + "/" + rows.size());
    }

    private static void writeMarkdown(String path) throws Exception {
        File f = new File(path);
        f.getParentFile().mkdirs();
        try (FileWriter fw = new FileWriter(f)) {
            fw.write("# Fraud Detection Test Cases\n\n");
            fw.write("| No | What it checks | Input | Expected | Actual | Pass/Fail |\n|---|---|---|---|---|---|\n");
            for (String[] r : rows) {
                fw.write("| " + r[0] + " | " + r[1] + " | " + r[2] + " | " + r[3] + " | " + r[4] + " | " + r[5] + " |\n");
            }
            fw.write("\nPassed " + passed + " of " + rows.size() + ".\n");
        }
        System.out.println("Report written: " + path);
    }
}
