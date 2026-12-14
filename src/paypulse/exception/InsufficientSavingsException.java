package paypulse.exception;

/**
 * Checked: raised when someone tries to take more out of the savings wallet than it holds.
 * It is a kind of InsufficientBalanceException (not enough money where it is being taken from),
 * so code that already handles that exception handles this one too.
 */
public class InsufficientSavingsException extends InsufficientBalanceException {
    public InsufficientSavingsException(String message) {
        super(message);
    }
}
