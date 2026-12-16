package paypulse.service;

import paypulse.exception.AccountFrozenException;
import paypulse.exception.DailyLimitExceededException;
import paypulse.exception.InsufficientBalanceException;
import paypulse.exception.InvalidAmountException;
import paypulse.model.SavingsTransfer;
import paypulse.model.Transaction;
import paypulse.model.User;
import paypulse.repository.TransactionRepository;
import paypulse.util.PaymentLog;

import java.sql.SQLException;

/**
 * Person B: carries out a payment for the logged-in user. It never reads input or prints,
 * so the console menu and the Swing screens can share it.
 * Order of work: check receiver, process, save to MySQL, record in history, tell the fraud checker, log.
 */
public class PaymentProcessor {

    private final UserService service;
    private final User sender;                       // the logged-in user
    private final HistoryService history;
    private final MonthlySpendTable spendTable;
    private final TransactionRepository txnRepo = new TransactionRepository();   // used only when MySQL is connected

    public PaymentProcessor(UserService service, User sender, HistoryService history, MonthlySpendTable spendTable) {
        this.service = service;
        this.sender = sender;
        this.history = history;
        this.spendTable = spendTable;
    }

    /**
     * Continues payment IDs after the stored ones and brings back this user's earlier payments.
     * Returns null if all went well, or the error text.
     */
    public String loadEarlierPayments() {
        if (service.isMemoryOnly()) {
            return null;
        }
        try {
            txnRepo.syncIdCounter();
            txnRepo.ensureSavingsTable();
            sender.setSavings(txnRepo.loadSavings(sender.getUpiId()));     // the savings wallet comes back too
            for (Transaction old : txnRepo.findByUser(sender.getUpiId())) {
                history.record(old);
            }
            return null;
        } catch (SQLException e) {
            return "Could not read stored payments: " + e.getMessage();
        }
    }

    /** The one rule for who can be paid. Returns null if the UPI ID is fine, or the reason it is not. */
    public String receiverProblem(String upi) {
        User receiver = service.getUser(upi);
        if (receiver == null) {
            return "No such user: " + upi;
        }
        if (receiver == sender) {
            return "You cannot pay yourself.";
        }
        return null;
    }

    /** Carries out a payment and keeps a record of the attempt, even when it fails. */
    public PaymentResult execute(Transaction t) {
        String problem = receiverProblem(t.getReceiverUpi());
        if (problem != null) {
            return new PaymentResult(t, false, problem, null);
        }
        User receiver = service.getUser(t.getReceiverUpi());
        boolean success = false;
        String message;
        String saveError = null;
        try {
            t.process(sender, receiver);
            spendTable.add(t);
            success = true;
            message = "Payment successful.";
        } catch (InsufficientBalanceException | DailyLimitExceededException e) {
            message = "Payment failed: " + e.getMessage();
        } catch (InvalidAmountException e) {
            message = "Invalid amount: " + e.getMessage();
        } catch (AccountFrozenException e) {
            message = "Payment refused: " + e.getMessage();
        } catch (IllegalStateException e) {
            message = "Database problem: " + e.getMessage();
        } finally {
            saveError = saveToDatabase(t, receiver);
            history.record(t);
            if (saveError == null) {
                FraudHub.report(t);                  // only saved payments reach the fraud checker
            }
            PaymentLog.add(t.getTxnType() + " " + t.getSenderUpi() + " -> " + t.getReceiverUpi()
                    + " " + t.getStatus());
        }
        return new PaymentResult(t, success, message, saveError);
    }

    /**
     * Moves the user's own money into or out of the savings wallet and keeps a record, even if it fails.
     * It is not a payment: no receiver, no fee, no daily limit, not counted as spending, and not sent to the fraud checker.
     */
    public PaymentResult executeSavings(SavingsTransfer t) {
        boolean success = false;
        String message;
        String saveError = null;
        try {
            t.process(sender, sender);
            success = true;
            message = t.isToSavings() ? "Moved to savings." : "Withdrawn from savings.";
        } catch (InsufficientBalanceException e) {          // also catches InsufficientSavingsException
            message = "Not done: " + e.getMessage();
        } catch (InvalidAmountException e) {
            message = "Invalid amount: " + e.getMessage();
        } finally {
            saveError = saveSavingsMove(t);
            history.record(t);
            PaymentLog.add(t.getTxnType() + " " + t.getSenderUpi() + " " + t.getStatus());
        }
        return new PaymentResult(t, success, message, saveError);
    }

    private String saveSavingsMove(SavingsTransfer t) {
        if (service.isMemoryOnly()) {
            return null;
        }
        try {
            txnRepo.saveSavingsMove(t, sender);
            return null;
        } catch (SQLException e) {
            return "Could not save savings move #" + t.getId() + " to the database: " + e.getMessage();
        }
    }

    /** Stores the payment and both balances in MySQL as one all-or-nothing step. Returns null if saved. */
    private String saveToDatabase(Transaction t, User receiver) {
        if (service.isMemoryOnly()) {
            return null;
        }
        try {
            txnRepo.savePayment(t, sender, receiver);
            return null;
        } catch (SQLException e) {
            return "Could not save payment #" + t.getId() + " to the database: " + e.getMessage();
        }
    }
}