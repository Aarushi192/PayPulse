package paypulse.gui;

import paypulse.repository.FraudFlagRepository;
import paypulse.service.FraudService;

// Saare admin screens ek hi FraudService / repository share karte hain (business logic yahin se, GUI mein nahi).
public class AdminContext {
    public final FraudService service = new FraudService();
    public final FraudFlagRepository repo = new FraudFlagRepository();
}
