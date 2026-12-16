package paypulse.exception;

/** Unchecked exception: the admin has frozen this account, so it cannot send payments. */
public class AccountFrozenException extends RuntimeException {
    public AccountFrozenException(String message) {
        super(message);
    }
}
