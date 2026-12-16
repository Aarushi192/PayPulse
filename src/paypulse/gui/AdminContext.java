package paypulse.gui;

import paypulse.repository.FraudFlagRepository;
import paypulse.service.FlagReviewService;
import paypulse.service.FraudService;
import paypulse.service.UserService;

// Saare admin screens ek hi FraudService / repository share karte hain (business logic yahin se, GUI mein nahi).
public class AdminContext {
    public final FraudService service = new FraudService();
    public final FraudFlagRepository repo = new FraudFlagRepository();
    public final FlagReviewService reviews = new FlagReviewService(repo);
    /** The shared account service (needed to freeze accounts). null if the admin window was opened on its own. */
    public final UserService users;

    public AdminContext() {
        this(null);
    }

    public AdminContext(UserService users) {
        this.users = users;
    }
}
