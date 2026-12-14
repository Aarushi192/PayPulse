package paypulse.ui;

import paypulse.model.BillPayment;
import paypulse.model.P2PTransaction;
import paypulse.model.SavingsTransfer;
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
 * PaymentInput asks the questions, PaymentProcessor moves the money,
 * PaymentReports shows the read-only screens.
 */
public class PaymentMenu {

    private final User sender;                       // the logged-in user
    private final UserService service;
    private final HistoryService history = new HistoryService();
    private final MonthlySpendTable spendTable;
    private final PaymentInput input;
    private final PaymentProcessor processor;
    private final PaymentReports reports;

    public PaymentMenu(UserService service, User sender, Scanner sc) {
        this.service = service;
        this.sender = sender;
        this.spendTable = new MonthlySpendTable(new ArrayList<>(new TreeSet<>(service.getUpiIds())));

        // Order matters: PaymentInput needs the processor, PaymentReports needs the input.
        this.processor = new PaymentProcessor(service, sender, history, spendTable);
        this.input = new PaymentInput(sc, service, sender, processor);
        this.reports = new PaymentReports(history, sender, input);

        String problem = processor.loadEarlierPayments();          // earlier payments and the savings wallet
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
                    case "13" -> savings();
                    case "14" -> {
                        System.out.println("Back to the account menu.");
                        return;
                    }
                    default -> System.out.println("Please enter a number from 1 to 14.");
                }
                if (sender.isLocked()) {             // 3 wrong PINs while confirming a payment
                    System.out.println("Your account is locked. You are logged out.");
                    return;
                }
            }
        } catch (NoSuchElementException e) {
            System.out.println("\nInput closed. Goodbye!");
        }
    }

    private void printMenu() {
        System.out.println("\n=== Payments (" + sender.getMaskedUpi() + ") ===");
        System.out.println(" 1. Send money");
        System.out.println(" 2. Pay a bill");
        System.out.println(" 3. Transaction history");
        System.out.println(" 4. View a receipt");
        System.out.println(" 5. Search payment notes");
        System.out.println(" 6. Monthly spending table");
        System.out.println(" 7. Recent receivers");
        System.out.println(" 8. Queue a payment");
        System.out.println(" 9. Send queued payments");
        System.out.println("10. Remove failed payments");
        System.out.println("11. Statistics");
        System.out.println("12. Export statement");
        System.out.println("13. Savings wallet");
        System.out.println("14. Back");
    }

    // ---------------- Send money (amount, receiver, optional message, then the PIN) ----------------
    private void sendMoney() {
        System.out.println("\n--- Send money --- (type 'cancel' at any question to go back)");
        Transaction t = askP2P();
        if (t != null && confirmWithPin(t)) {
            show(processor.execute(t));
        }
    }

    /** Asks the questions and builds the payment. Returns null if the user cancels. */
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

    // ---------------- Pay a bill (amount, biller, what the bill is for, then the PIN) ----------------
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
        String billFor = "";
        while (billFor.isEmpty()) {
            billFor = input.ask("Bill for (e.g. Electricity): ");
            if (billFor.equalsIgnoreCase("cancel")) {
                return;
            }
        }
        Transaction bill = new BillPayment(sender.getUpiId(), biller.getUpiId(), amount, billFor);
        if (confirmWithPin(bill)) {
            show(processor.execute(bill));
        }
    }

    // ---------------- Savings wallet ----------------
    private void savings() {
        System.out.printf("%n--- Savings wallet ---%nSpendable balance: %.2f   In savings: %.2f   Total: %.2f%n",
                sender.getBalance(), sender.getSavings(), sender.getBalance() + sender.getSavings());
        System.out.println("1. Add to savings   2. Withdraw to balance   3. Back");
        String choice = input.ask("Choose: ");
        if (!choice.equals("1") && !choice.equals("2")) {
            return;
        }
        boolean toSavings = choice.equals("1");
        Double amount = input.askAmount();
        if (amount == null) {
            return;
        }
        System.out.printf("%n%s %.2f%n", toSavings ? "Move to savings:" : "Withdraw from savings:", amount);
        if (!input.askPin("Enter UPI PIN (or 'cancel'): ")) {
            return;
        }
        PaymentResult result = processor.executeSavings(new SavingsTransfer(sender.getUpiId(), amount, toSavings));
        System.out.println(result.message());
        if (result.saveError() != null) {
            System.out.println(result.saveError());
        }
        System.out.printf("Spendable balance: %.2f   In savings: %.2f%n", sender.getBalance(), sender.getSavings());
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
            return;                                  // they stay in the queue
        }
        Transaction t;
        while ((t = history.nextPending()) != null) {   // oldest first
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