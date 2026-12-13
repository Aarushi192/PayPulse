package paypulse.gui;

import paypulse.exception.AccountLockedException;
import paypulse.exception.InvalidPinException;
import paypulse.model.Transaction;
import paypulse.model.User;

import javax.swing.*;
import java.awt.*;

/**
 * Person B: the UPI PIN confirmation dialog (like GPay). It uses the same User.login() check as the
 * login screen, so wrong PINs are counted and 3 wrong ones lock the account.
 */
final class PinPrompt {

    private PinPrompt() { }

    /** "Pay 200.00 + fee 2.00 to Bescom (be****@upi)" */
    static String summary(PaymentContext ctx, Transaction t) {
        User to = ctx.service.getUser(t.getReceiverUpi());
        String fee = t.calculateFee() > 0 ? String.format(" + fee %.2f", t.calculateFee()) : "";
        return String.format("Pay %.2f%s to %s (%s)", t.getAmount(), fee, to.getName(), to.getMaskedUpi());
    }

    /**
     * Asks for the PIN until it is right or the user cancels.
     * @param onLocked runs if the account gets locked, so the window can close
     * @return true only if the PIN was right
     */
    static boolean confirm(Component parent, PaymentContext ctx, String summary, Runnable onLocked) {
        while (true) {
            JPasswordField pinField = new JPasswordField(8);
            pinField.addAncestorListener(new javax.swing.event.AncestorListener() {
                @Override public void ancestorAdded(javax.swing.event.AncestorEvent e) { pinField.requestFocusInWindow(); }
                @Override public void ancestorRemoved(javax.swing.event.AncestorEvent e) { }
                @Override public void ancestorMoved(javax.swing.event.AncestorEvent e) { }
            });
            JPanel panel = new JPanel(new GridLayout(0, 1, 4, 4));
            panel.add(new JLabel(summary));
            panel.add(new JLabel("Enter your 4-digit UPI PIN:"));
            panel.add(pinField);

            int choice = JOptionPane.showConfirmDialog(parent, panel, "Confirm with UPI PIN",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (choice != JOptionPane.OK_OPTION) {
                return false;
            }
            try {
                ctx.sender.login(new String(pinField.getPassword()).trim());
                return true;
            } catch (InvalidPinException e) {
                saveInBackground(ctx);                       // keep the wrong-attempt count
                GuiMessages.error(parent, "Wrong PIN", e.getMessage());
            } catch (AccountLockedException e) {
                saveInBackground(ctx);                       // keep the lock
                GuiMessages.error(parent, "Account locked", e.getMessage() + " You are being logged out.");
                onLocked.run();
                return false;
            }
        }
    }

    /** Saving the user writes to MySQL, so it must not run on the Swing thread. */
    private static void saveInBackground(PaymentContext ctx) {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                ctx.service.saveUser(ctx.sender);
                return null;
            }
        }.execute();
    }
}
