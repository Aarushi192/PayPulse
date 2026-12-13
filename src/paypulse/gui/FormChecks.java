package paypulse.gui;

import paypulse.exception.InvalidUPIException;
import paypulse.util.ValidationUtil;

import javax.swing.*;
import java.awt.*;

/** Person B: the checks shared by the Send money and Pay bill forms. Each shows a dialog and returns null if the input is bad. */
final class FormChecks {

    private FormChecks() { }

    /** Reads a receiver UPI ID: valid format, exists, and is not the sender. */
    static String receiver(Component parent, PaymentContext ctx, JTextField field) {
        String upi = field.getText().trim();
        try {
            ValidationUtil.validateUpi(upi);
        } catch (InvalidUPIException e) {
            fail(parent, field, "Invalid UPI ID", e.getMessage());
            return null;
        }
        String problem = ctx.processor.receiverProblem(upi);
        if (problem != null) {
            fail(parent, field, "Cannot pay this UPI ID", problem);
            return null;
        }
        return upi;
    }

    /** Reads an amount: a number above zero. */
    static Double amount(Component parent, JTextField field) {
        try {
            return ValidationUtil.parseAmount(field.getText());
        } catch (IllegalArgumentException e) {
            fail(parent, field, "Invalid amount", e.getMessage());
            return null;
        }
    }

    private static void fail(Component parent, JTextField field, String title, String message) {
        GuiMessages.warning(parent, title, message);
        field.requestFocusInWindow();
        field.selectAll();
    }
}
