package paypulse.util;

import paypulse.exception.InvalidPinException;
import paypulse.exception.InvalidUPIException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/** Validation helpers: Strings, wrappers and Predicate rules. The only place where input rules live. */
public class ValidationUtil {

    private ValidationUtil() { }

    /** Cleaned and validated account fields, shared by registration and CSV import. */
    public record AccountDetails(String upiId, String name, String pin) { }

    // ---------- Reusable rules as Predicate<String> (lambdas) ----------
    public static final Predicate<String> NOT_BLANK = s -> s != null && !s.isBlank();
    public static final Predicate<String> HAS_ONE_AT =
            s -> s.contains("@") && s.indexOf('@') == s.lastIndexOf('@');
    public static final Predicate<String> HANDLE_OK =
            s -> s.split("@", -1)[0].matches("[a-z0-9._]{3,}");
    public static final Predicate<String> BANK_OK =
            s -> s.split("@", -1)[1].matches("[a-z]{2,}");

    /** Ordered rules: the first failing rule decides the error message. */
    private static final Map<String, Predicate<String>> UPI_RULES = new LinkedHashMap<>();
    // ---------- Weak PIN rules (used by Change PIN) ----------
    public static final Predicate<String> ALL_SAME_DIGITS = p -> p.chars().distinct().count() == 1;      // 0000, 1111
    public static final Predicate<String> RUN_OF_DIGITS =
            p -> "0123456789".contains(p) || "9876543210".contains(p);                                    // 1234, 4321
    public static final Predicate<String> IS_WEAK_PIN = ALL_SAME_DIGITS.or(RUN_OF_DIGITS);

    /** Throws if the PIN is easy to guess. Call it only after parsePin has checked the format. */
    public static void checkNotWeak(String pin) throws InvalidPinException {
        if (IS_WEAK_PIN.test(pin)) {
            throw new InvalidPinException(
                    "That PIN is too easy to guess (like 0000, 1111, 1234 or 4321). Choose another.");
        }
    }

    static {
        UPI_RULES.put("UPI ID cannot be empty.", NOT_BLANK);
        UPI_RULES.put("UPI ID must contain exactly one '@'.", HAS_ONE_AT);
        UPI_RULES.put("Part before '@' needs 3+ lowercase letters, digits, '.' or '_'.", HANDLE_OK);
        UPI_RULES.put("Part after '@' needs 2+ lowercase letters.", BANK_OK);
    }

    /** Valid format: handle@bank, e.g. ravi@upi. Throws if the format is wrong. */
    public static void validateUpi(String upiId) throws InvalidUPIException {
        for (Map.Entry<String, Predicate<String>> rule : UPI_RULES.entrySet()) {
            if (!rule.getValue().test(upiId)) {
                throw new InvalidUPIException(rule.getKey());
            }
        }
    }

    /** True or false version, handy for streams and filters. */
    public static final Predicate<String> IS_VALID_UPI = s -> {
        try {
            validateUpi(s);
            return true;
        } catch (InvalidUPIException e) {
            return false;
        }
    };

    /** "  rAVi   kUMAR " becomes "Ravi Kumar". */
    public static String cleanName(String rawName) {
        if (rawName == null || rawName.trim().isEmpty()) {
            return "";
        }
        String[] words = rawName.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(w.substring(0, 1).toUpperCase()).append(w.substring(1).toLowerCase());
        }
        return sb.toString();
    }

    /** Cleans the name and checks it: letters, spaces, '.', '-' or apostrophe only, 2 to 50 characters. */
    public static String validateName(String rawName) {
        String name = cleanName(rawName);
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Name cannot be empty.");
        }
        if (!name.matches("[\\p{L}][\\p{L}\\p{M} .'-]{1,49}")) {
            throw new IllegalArgumentException(
                    "Name can contain only letters and spaces (no numbers or symbols), 2 to 50 characters.");
        }
        return name;
    }

    /** A PIN is exactly 4 digits. Returns it as a String so leading zeros are kept. */
    public static String parsePin(String rawPin) throws InvalidPinException {
        if (rawPin == null) {
            throw new InvalidPinException("PIN cannot be empty.");
        }
        String pin = rawPin.trim();
        try {
            Integer.parseInt(pin);                 // fails for letters
        } catch (NumberFormatException e) {
            throw new InvalidPinException("PIN must contain digits only.", e);
        }
        if (pin.length() != 4) {
            throw new InvalidPinException("PIN must be exactly 4 digits.");
        }
        return pin;
    }

    /** Validates UPI ID, name and PIN together. Registration and CSV import both call this. */
    public static AccountDetails validateAccount(String upiId, String rawName, String rawPin)
            throws InvalidUPIException, InvalidPinException {
        validateUpi(upiId);
        return new AccountDetails(upiId, validateName(rawName), parsePin(rawPin));
    }

    /** Parses a money amount. Must be a number greater than zero. */
    public static double parseAmount(String raw) {
        try {
            double amount = Double.parseDouble(raw.trim());
            if (Double.isNaN(amount) || Double.isInfinite(amount) || Double.compare(amount, 0.0) <= 0) {
                throw new IllegalArgumentException("Amount must be greater than zero.");
            }
            return amount;
        } catch (NumberFormatException | NullPointerException e) {
            throw new IllegalArgumentException("Amount must be a number.", e);
        }
    }
}