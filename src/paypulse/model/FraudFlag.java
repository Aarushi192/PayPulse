package paypulse.model;

import java.time.LocalDateTime;

/** One fraud alert for one transaction. Natural order = highest risk first. */
public class FraudFlag implements Comparable<FraudFlag> {

    public static final int LOW = 1;
    public static final int MEDIUM = 2;
    public static final int HIGH = 3;

    private static int totalFlags = 0;

    private int id;
    private final int transactionId;
    private final String senderUpi;
    private final String reason;
    private final int riskScore;
    private final LocalDateTime flaggedAt;
    private ReviewStatus reviewStatus = ReviewStatus.PENDING;   // admin's decision
    private String reviewNote = "";

    /** New flag with sender UPI. */
    public FraudFlag(int transactionId, String senderUpi, String reason, int riskScore) {
        this(0, transactionId, senderUpi, reason, riskScore, LocalDateTime.now());
    }

    /** Flag with database ID. */
    public FraudFlag(int id, int transactionId, String senderUpi,
                     String reason, int riskScore) {
        this(id, transactionId, senderUpi, reason, riskScore, LocalDateTime.now());
    }

    /** Full constructor, also used when loading from MySQL. */
    public FraudFlag(int id, int transactionId, String senderUpi,
                     String reason, int riskScore, LocalDateTime flaggedAt) {
        this.id = id;
        this.transactionId = transactionId;
        this.senderUpi = senderUpi;
        this.reason = reason;
        this.riskScore = riskScore;
        this.flaggedAt = flaggedAt;
        totalFlags++;
    }
    // Backward-compatible constructors for existing demos and tests.
    public FraudFlag(int transactionId, String reason, int riskScore) {
        this(0, transactionId, null, reason, riskScore, LocalDateTime.now());
    }

    public FraudFlag(int id, int transactionId, String reason, int riskScore) {
        this(id, transactionId, null, reason, riskScore, LocalDateTime.now());
    }

    public static int getTotalFlags() {
        return totalFlags;
    }

    public static String riskLabel(int score) {
        switch (score) {
            case LOW: return "LOW";
            case MEDIUM: return "MEDIUM";
            default: return "HIGH";
        }
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getTransactionId() { return transactionId; }
    public String getSenderUpi() { return senderUpi; }
    public String getReason() { return reason; }
    public int getRiskScore() { return riskScore; }
    public LocalDateTime getFlaggedAt() { return flaggedAt; }
    public ReviewStatus getReviewStatus() { return reviewStatus; }
    public String getReviewNote() { return reviewNote; }

    /** Records the admin's decision on this object (the repository saves it to MySQL). */
    public void markReviewed(ReviewStatus status, String note) {
        this.reviewStatus = (status == null) ? ReviewStatus.PENDING : status;
        this.reviewNote = (note == null) ? "" : note;
    }

    @Override
    public int compareTo(FraudFlag other) {
        int byRisk = Integer.compare(other.riskScore, this.riskScore);
        return byRisk != 0 ? byRisk :
                Integer.compare(this.transactionId, other.transactionId);
    }

    @Override
    public String toString() {
        return String.format(
                "Flag#%d txn=%d sender=%s risk=%s (%s)",
                id, transactionId, senderUpi,
                riskLabel(riskScore), reason
        );
    }
}