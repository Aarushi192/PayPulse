package paypulse.gui;

import paypulse.model.Transaction;
import paypulse.service.PaymentResult;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;

/**
 * Person B: runs payments on a background thread with a SwingWorker, so the window never freezes
 * while MySQL is working. Results are shown back on the Swing thread.
 */
final class PaymentRunner {

    private PaymentRunner() { }

    /** Runs one payment. */
    static void runOne(Component parent, PaymentContext ctx, Transaction t) {
        Deque<Transaction> one = new ArrayDeque<>();
        one.add(t);
        run(parent, ctx, one::poll);
    }

    /**
     * @param source gives the next payment to run, or null when there are no more
     *               (one payment for Send money, the whole queue for "Send queued")
     */
    static void run(Component parent, PaymentContext ctx, Supplier<Transaction> source) {
        ctx.setBusy(true, "Processing payment...");
        new SwingWorker<List<PaymentResult>, Void>() {
            @Override
            protected List<PaymentResult> doInBackground() {
                List<PaymentResult> results = new ArrayList<>();
                Transaction t;
                while ((t = source.get()) != null) {
                    results.add(ctx.processor.execute(t));       // database work happens here, off the Swing thread
                }
                return results;
            }

            @Override
            protected void done() {
                List<PaymentResult> results;
                try {
                    results = get();
                } catch (Exception e) {
                    ctx.setBusy(false, "Payment failed");
                    GuiMessages.error(parent, "Payment error", e);
                    return;
                }
                ctx.setBusy(false, results.size() + " payment(s) processed");
                show(parent, results);
            }
        }.execute();
    }

    private static void show(Component parent, List<PaymentResult> results) {
        if (results.size() == 1) {
            PaymentResult r = results.get(0);
            if (r.success()) {
                GuiMessages.receipt(parent, r.transaction());
            } else {
                GuiMessages.error(parent, "Payment failed", r.message());
            }
            if (r.saveError() != null) {
                GuiMessages.warning(parent, "Database problem", r.saveError());
            }
            return;
        }
        long ok = results.stream().filter(PaymentResult::success).count();
        StringBuilder text = new StringBuilder(ok + " of " + results.size() + " queued payment(s) succeeded.\n\n");
        for (PaymentResult r : results) {
            text.append("#").append(r.transaction().getId()).append(": ").append(r.message());
            if (r.saveError() != null) {
                text.append("  (").append(r.saveError()).append(")");
            }
            text.append('\n');
        }
        GuiMessages.info(parent, "Queued payments", text.toString());
    }
}
