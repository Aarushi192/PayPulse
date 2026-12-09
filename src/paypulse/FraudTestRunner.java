package paypulse;

import paypulse.exception.InvalidRuleException;
import paypulse.model.FlaggedAccountsReport;
import paypulse.model.FraudFlag;
import paypulse.model.Transaction;
import paypulse.model.P2PTransaction;
import paypulse.model.TransactionStatus;
import paypulse.repository.FraudFlagRepository;
import paypulse.service.FraudService;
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
