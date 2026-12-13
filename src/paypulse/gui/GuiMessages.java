package paypulse.gui;

import paypulse.model.Transaction;
import paypulse.util.ReceiptFormatter;

import javax.swing.*;
import java.awt.*;

/** Person B: the pop-up dialogs used by every payment screen (errors, information, receipts). */
final class GuiMessages {

    private GuiMessages() { }

    static void error(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.ERROR_MESSAGE);
    }

    static void warning(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.WARNING_MESSAGE);
    }

    static void info(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    /** Shows an unexpected exception. A SwingWorker wraps the real cause, so look inside it. */
    static void error(Component parent, String title, Throwable problem) {
        Throwable real = problem.getCause() != null ? problem.getCause() : problem;
        error(parent, title, real.getMessage() != null ? real.getMessage() : real.toString());
    }

    /** A receipt in a fixed-width font so the columns line up. */
    static void receipt(Component parent, Transaction t) {
        JTextArea area = new JTextArea(ReceiptFormatter.receipt(t));
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        area.setEditable(false);
        JOptionPane.showMessageDialog(parent, area, "Receipt #" + t.getId(), JOptionPane.PLAIN_MESSAGE);
    }
}
