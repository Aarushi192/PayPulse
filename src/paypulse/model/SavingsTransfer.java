package paypulse.model;

import paypulse.exception.InsufficientBalanceException;

import java.time.LocalDateTime;

/**
 * Person B: moves the user's own money between the spendable balance and the savings wallet.
 * It is a Transaction like any payment (same ID, status and history), but the sender and the
 * receiver are the same person, there is no fee, and it never counts as money spent.
 */
public class SavingsTransfer extends Transaction {

    public static final String SAVE = "SAVE";        // spendable balance -> savings
    public static final String UNSAVE = "UNSAVE";    // savings -> spendable balance

    private final boolean toSavings;

    public SavingsTransfer(String upiId, double amount, boolean toSavings) {
        super(upiId, upiId, amount, toSavings ? "Moved to savings" : "Withdrawn from savings");
        this.toSavings = toSavings;
    }

    /** Rebuilds a stored savings move (used by TransactionRepository). */
    public SavingsTransfer(int id, String upiId, double amount, String note, LocalDateTime timestamp,
                           TransactionStatus status, boolean toSavings) {
        super(id, upiId, upiId, amount, note, timestamp, status);
        this.toSavings = toSavings;
    }

    public boolean isToSavings() { return toSavings; }

    @Override
    public double calculateFee() { return 0.0; }

    @Override
    public String getTxnType() { return toSavings ? SAVE : UNSAVE; }

    /** The receiver is the same user, so it is ignored. The lock on the user makes check + move one step. */
    @Override
    public void process(User user, User ignored) throws InsufficientBalanceException {
        synchronized (user) {
            try {
                validate();
                if (toSavings) {
                    user.moveToSavings(getAmount());
                } else {
                    user.moveFromSavings(getAmount());
                }
                setStatus(TransactionStatus.SUCCESS);
            } catch (InsufficientBalanceException | RuntimeException e) {   // InsufficientSavingsException is one too
                setStatus(TransactionStatus.FAILED);
                throw e;
            }
        }
    }
}
