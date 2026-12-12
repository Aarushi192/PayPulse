package paypulse.ui;

import paypulse.model.BillPayment;
import paypulse.model.P2PTransaction;
import paypulse.model.Transaction;
import paypulse.model.User;
import paypulse.service.HistoryService;
import paypulse.service.MonthlySpendTable;
import paypulse.service.PaymentProcessor;
import paypulse.service.PaymentResult;
import paypulse.service.UserService;
import paypulse.util.ReceiptFormatter;

import java.util.ArrayList;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.TreeSet;

/**
 * Console menu for Person B. It only shows the menu and joins the pieces together:
 * PaymentInput asks the questions, PaymentProcessor moves the money, PaymentReports shows the read-only screens.
 */
public class PaymentMenu {

    private final User sender;                       // the logged-in user
    private final UserService service;
    private final HistoryService history = new HistoryService();
    private final MonthlySpendTable spendTable;
    private final PaymentProcessor processor;
    private final PaymentInput input;
    private final PaymentReports reports;

    public PaymentMenu(UserService service, User sender, Scanner sc) {
        this.service = service;
        this.sender = sender;
        this.spendTable = new MonthlySpendTable(new ArrayList<>(new TreeSet<>(service.getUpiIds())));
        this.processor = new PaymentProcessor(service, sender, history, spendTable);
        this.input = new PaymentInput(sc, service, sender, processor);
        this.reports = new PaymentReports(history, sender, input);

        String problem = processor.loadEarlierPayments();
        if (problem != null) {
            System.out.println(problem);
        }
    }

    // ---------------- Main menu ----------------
    public void run() {
        try {
            while (true) {
                printMenu();
                switch (input.ask("Choose: ")) {
                    case "1" -> sendMoney();
                    case "2" -> payBill();
                    case "3" -> reports.showHistory();
                    case "4" -> reports.showReceipt();
                    case "5" -> reports.searchNotes();
                    case "6" -> System.out.println("\n" + spendTable.render());
                    case "7" -> reports.showRecentReceivers();
                    case "8" -> queuePayment();
                    case "9" -> sendQueued();
                    case "10" -> System.out.println("Removed " + history.removeFailed() + " failed payment(s).");
                    case "11" -> reports.showStatistics();
                    case "12" -> reports.exportStatement();
                    case "13" -> {
                        System.out.println("Goodbye!");
                        return;
                    }
                    default -> System.out.println("Please enter a number from 1 to 13.");
                }
                if (input.isLoggedOut()) {
                    return;                          // account locked: back to the login screen
                }
            }
        } catch (NoSuchElementException e) {
            System.out.println("\nInput closed. Goodbye!");
        }
    }

    private void printMenu() {
        System.out.println("\n=== PayPulse: Payments (" + sender.getMaskedUpi() + ") ===");
        System.out.printf("Balance: %.2f%n", sender.getBalance());
        System.out.println("1. Send money");
        System.out.println("2. Pay a bill");
        System.out.println("3. Payment history");
        System.out.println("4. Show a receipt");
        System.out.println("5. Search notes");
        System.out.println("6. Monthly spend table");
        System.out.println("7. Recent receivers");
        System.out.println("8. Queue a payment for later");
        System.out.println("9. Send queued payments");
        System.out.println("10. Remove failed payments from history");
        System.out.println("11. Statistics");
        System.out.println("12. Export statement to a file");
        System.out.println("13. Exit");
    }

    // ---------------- Send money (asks: amount, then UPI ID, then an optional message, then the PIN) ----------------
    private void sendMoney() {
        System.out.println("\n--- Send money --- (type 'cancel' at any question to go back)");
        Transaction t = askP2P();
        if (t != null && confirmWithPin(t)) {
            show(processor.execute(t));
        }
    }

    /** Asks the three questions and builds the payment. Returns null if the user cancels. */
    private Transaction askP2P() {
        Double amount = input.askAmount();
        if (amount == null) {
            return null;
        }
        User receiver = input.askReceiver("Send to (UPI ID): ");
        if (receiver == null) {
            return null;
        }
        String note = "";
        if (input.askYesNo("Add a message? (y/n): ")) {
            note = input.ask("Message: ");
        }
        return new P2PTransaction(sender.getUpiId(), receiver.getUpiId(), amount, note);
    }

    // ---------------- Pay a bill (asks: amount, then biller UPI ID, then what the bill is for, then the PIN) ----------------
    private void payBill() {
        System.out.println("\n--- Pay a bill --- (type 'cancel' at any question to go back)");
        Double amount = input.askAmount();
        if (amount == null) {
            return;
        }
        User biller = input.askReceiver("Biller UPI ID (e.g. bescom@upi): ");
        if (biller == null) {
            return;
        }
        String billerName = "";
        while (billerName.isEmpty()) {
            billerName = input.ask("Bill for (e.g. Electricity): ");
        }
        Transaction bill = new BillPayment(sender.getUpiId(), biller.getUpiId(), amount, billerName);
        if (confirmWithPin(bill)) {
            show(processor.execute(bill));
        }
    }

    // ---------------- Queue: send later ----------------
    private void queuePayment() {
        System.out.println("\n--- Queue a payment --- (type 'cancel' at any question to go back)");
        Transaction t = askP2P();
        if (t != null) {
            history.queuePending(t);
            System.out.println("Queued. Payments waiting: " + history.pendingCount());
        }
    }

    private void sendQueued() {
        if (history.pendingCount() == 0) {
            System.out.println("No queued payments.");
            return;
        }
        System.out.println("\n" + history.pendingCount() + " queued payment(s) are ready to send.");
        if (!input.askPin("Enter UPI PIN to send them (or 'cancel'): ")) {
            return;                                          // they stay in the queue
        }
        Transaction t;
        while ((t = history.nextPending()) != null) {        // oldest first
            System.out.println("\nSending queued payment #" + t.getId() + " ...");
            show(processor.execute(t));
        }
    }

    // ---------------- Helpers ----------------
    /** Shows what is about to be paid, then asks for the PIN (like GPay). True only if the PIN was right. */
    private boolean confirmWithPin(Transaction t) {
        User to = service.getUser(t.getReceiverUpi());
        String fee = t.calculateFee() > 0 ? String.format(" + fee %.2f", t.calculateFee()) : "";
        System.out.printf("%nPay %.2f%s to %s (%s)%n", t.getAmount(), fee, to.getName(), to.getMaskedUpi());
        return input.askPin("Enter UPI PIN (or 'cancel'): ");
    }

    /** Prints the outcome of a payment: the message, the receipt if it worked, and any database problem. */
    private void show(PaymentResult result) {
        System.out.println(result.message());
        if (result.success()) {
            System.out.println();
            System.out.println(ReceiptFormatter.receipt(result.transaction()));
        }
        if (result.saveError() != null) {
            System.out.println(result.saveError());
        }
    }
}