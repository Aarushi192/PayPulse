package paypulse.model;

/** Outcome of an admin's review of a fraud flag. Stored as text (the enum name) in fraud_flags.review_status. */
public enum ReviewStatus {
    PENDING("Pending review"),
    CONFIRMED_FRAUD("Confirmed fraud"),
    FALSE_ALARM("False alarm");

    private final String label;

    ReviewStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** True for the two outcomes an admin can choose (PENDING is only the starting state). */
    public boolean isDecision() {
        return this != PENDING;
    }

    /** Reads the database text. Unknown or empty text counts as PENDING instead of crashing. */
    public static ReviewStatus fromDb(String text) {
        if (text == null) {
            return PENDING;
        }
        try {
            return valueOf(text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return PENDING;
        }
    }

    @Override
    public String toString() {
        return label;
    }
}
