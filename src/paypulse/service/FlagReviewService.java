package paypulse.service;

import paypulse.model.ReviewStatus;
import paypulse.repository.FraudFlagRepository;

import java.sql.SQLException;

/**
 * Person C: the admin marks a fraud flag as CONFIRMED_FRAUD or FALSE_ALARM, with a note.
 * All the rules are here, so the console menu and the Swing screen share them.
 */
public class FlagReviewService {

    public static final int MAX_NOTE_LENGTH = 255;          // review_note column size

    private final FraudFlagRepository repository;

    public FlagReviewService(FraudFlagRepository repository) {
        this.repository = repository;
    }

    /**
     * Validates first (so a bad request never touches the database), then saves the review.
     * IllegalArgumentException = the admin's input is wrong. SQLException = the database failed.
     */
    public void review(int flagId, ReviewStatus status, String rawNote) throws SQLException {
        if (status == null || !status.isDecision()) {
            throw new IllegalArgumentException("Choose Confirmed fraud or False alarm.");
        }
        String note = rawNote == null ? "" : rawNote.trim();
        if (note.isEmpty()) {
            throw new IllegalArgumentException("Please write a short note.");
        }
        if (note.length() > MAX_NOTE_LENGTH) {
            throw new IllegalArgumentException("Note is too long (max " + MAX_NOTE_LENGTH + " characters).");
        }
        if (!repository.review(flagId, status, note)) {
            throw new IllegalArgumentException("No flag with id " + flagId
                    + ". (Only flags saved in the database can be reviewed.)");
        }
    }
}
