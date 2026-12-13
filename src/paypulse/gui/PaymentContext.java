package paypulse.gui;

import paypulse.model.User;
import paypulse.service.HistoryService;
import paypulse.service.MonthlySpendTable;
import paypulse.service.PaymentProcessor;
import paypulse.service.UserService;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Person B: everything the payment screens share for one logged-in user.
 * All business logic stays in the service classes; the screens only call them.
 * Panels register a listener and refresh themselves whenever fireChanged() runs.
 */
public class PaymentContext {

    public final UserService service;
    public final User sender;
    public final HistoryService history = new HistoryService();
    public final MonthlySpendTable spendTable;
    public final PaymentProcessor processor;

    private final List<Runnable> listeners = new ArrayList<>();
    private boolean busy = false;                    // true while a payment is being processed (EDT only)
    private String status = "Ready";

    public PaymentContext(UserService service, User sender) {
        this.service = service;
        this.sender = sender;
        this.spendTable = new MonthlySpendTable(new ArrayList<>(new TreeSet<>(service.getUpiIds())));
        this.processor = new PaymentProcessor(service, sender, history, spendTable);
    }

    /** Reads this user's earlier payments from MySQL. Slow, so call it from a SwingWorker. Returns an error text or null. */
    public String loadEarlierPayments() {
        return processor.loadEarlierPayments();
    }

    public void addListener(Runnable refresh) {
        listeners.add(refresh);
    }

    /** Tells every screen to redraw. Call on the Swing thread. */
    public void fireChanged() {
        for (Runnable r : listeners) {
            r.run();
        }
    }

    public boolean isBusy() {
        return busy;
    }

    public void setBusy(boolean busy, String status) {
        this.busy = busy;
        this.status = status;
        fireChanged();
    }

    public String getStatus() {
        return status;
    }
}
