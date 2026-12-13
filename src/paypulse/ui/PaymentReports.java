package paypulse.ui;

import paypulse.model.Transaction;
import paypulse.model.User;
import paypulse.service.BackupService;
import paypulse.service.HistoryService;
import paypulse.service.PaymentAnalytics;
import paypulse.service.StatementExporter;
import paypulse.util.ReceiptFormatter;

import java.io.File;
import java.io.IOException;
import java.util.List;

/** Person B: the read-only screens (history, receipts, search, statistics, export). They never move money. */
public class PaymentReports {

    private final HistoryService history;
    private final User sender;
    private final PaymentInput input;

    public PaymentReports(HistoryService history, User sender, PaymentInput input) {
        this.history = history;
        this.sender = sender;
        this.input = input;
    }

    public void showHistory() {
        System.out.println("\n--- Payment history ---");
        if (history.size() == 0) {
            System.out.println("No payments yet.");
            return;
        }
        System.out.println("1. Oldest first  2. Newest first  3. Biggest amount first");
        List<Transaction> list;
        switch (input.ask("Sort by (1-3, default 1): ")) {
            case "2" -> list = history.newestFirst();
            case "3" -> list = history.sortedByAmount();
            default -> list = history.oldestFirst();
        }
        printTable(list);
    }

    public void showReceipt() {
        String rawId = input.ask("Payment ID: ");
        try {
            int id = Integer.parseInt(rawId);
            Transaction t = history.findById(id);             // HashMap lookup
            if (t == null) {
                System.out.println("No payment with ID " + id + " in this session.");
            } else {
                System.out.println("\n" + ReceiptFormatter.receipt(t));
            }
        } catch (NumberFormatException e) {
            System.out.println("The ID must be a number.");
        }
    }

    public void searchNotes() {
        String keyword = input.ask("Search notes for: ");
        List<Transaction> found = ReceiptFormatter.searchNotes(history.getAll(), keyword);
        if (found.isEmpty()) {
            System.out.println("No notes contain \"" + keyword + "\".");
            return;
        }
        printTable(found);
    }

    public void showRecentReceivers() {
        List<String> recent = history.recentReceivers(5);
        if (recent.isEmpty()) {
            System.out.println("You have not paid anyone yet.");
            return;
        }
        System.out.println("\nRecent receivers (latest first):");
        for (String upi : recent) {
            System.out.println(" - " + upi);
        }
    }

    /** Statistics, worked out with streams. */
    public void showStatistics() {
        List<Transaction> sent = history.sentBy(sender.getUpiId());     // received payments are not money sent
        if (sent.isEmpty()) {
            System.out.println("No payments yet.");
            return;
        }
        PaymentAnalytics stats = new PaymentAnalytics(sent);
        System.out.println("\n--- Statistics ---");
        System.out.printf("Total sent     : %.2f%n", stats.totalSent());
        System.out.printf("Fees paid      : %.2f%n", stats.totalFees());
        System.out.printf("Average amount : %.2f%n", stats.averageAmount().orElse(0));
        System.out.println("Biggest        : " + stats.biggest().map(Transaction::toString).orElse("none"));
        System.out.println("Per receiver   : " + stats.sentPerReceiver());
        System.out.println("By type        : " + stats.countByType());
        System.out.println("Success/other  : " + stats.successVersusOthers());
    }

    /** Writes the statement as CSV and text files, then backs up the CSV. */
    public void exportStatement() {
        if (history.size() == 0) {
            System.out.println("No payments to export.");
            return;
        }
        String handle = sender.getUpiId().substring(0, sender.getUpiId().indexOf('@'));
        File csv = new File("statements", handle + "_statement.csv");
        File txt = new File("statements", handle + "_statement.txt");
        StatementExporter exporter = new StatementExporter();
        try {
            int rows = exporter.exportCsv(history.getAll(), csv);
            exporter.exportText(history.getAll(), txt);
            File copy = new BackupService(new File("backups")).backup(csv);
            System.out.println("Saved " + rows + " payment(s) to " + csv.getPath() + " and " + txt.getPath());
            System.out.println("Backup copy: " + copy.getPath());
        } catch (IOException e) {
            System.out.println("Could not write the statement: " + e.getMessage());
        }
    }

    private void printTable(List<Transaction> list) {
        System.out.println(ReceiptFormatter.tableHeader());
        for (Transaction t : list) {
            System.out.println(ReceiptFormatter.tableRow(t));
        }
    }
}
