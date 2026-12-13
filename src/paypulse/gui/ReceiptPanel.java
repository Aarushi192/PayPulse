package paypulse.gui;

import paypulse.model.Transaction;
import paypulse.util.ReceiptFormatter;

import javax.swing.*;
import java.awt.*;

/** Person B: look up any payment by its ID and read its receipt. */
public class ReceiptPanel extends JPanel {

    private final PaymentContext ctx;
    private final JTextField idField = new JTextField(8);
    private final JTextArea receiptArea = new JTextArea(14, 40);

    public ReceiptPanel(PaymentContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        top.add(new JLabel("Payment ID"));
        top.add(idField);
        JButton show = new JButton("Show receipt");
        top.add(show);
        add(top, BorderLayout.NORTH);

        receiptArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        receiptArea.setEditable(false);
        receiptArea.setText("Enter a payment ID and press Show receipt.\nYou can also double-click a row in the History tab.");
        add(new JScrollPane(receiptArea), BorderLayout.CENTER);

        show.addActionListener(e -> lookUp());
        idField.addActionListener(e -> lookUp());
    }

    /** Called by the History tab so a double-click lands here with the receipt already shown. */
    public void showReceipt(int id) {
        idField.setText(String.valueOf(id));
        lookUp();
    }

    private void lookUp() {
        int id;
        try {
            id = Integer.parseInt(idField.getText().trim());
        } catch (NumberFormatException e) {
            GuiMessages.warning(this, "Invalid ID", "The payment ID must be a number.");
            return;
        }
        Transaction t = ctx.history.findById(id);                 // HashMap lookup
        if (t == null) {
            receiptArea.setText("No payment with ID " + id + " in your history.");
        } else {
            receiptArea.setText(ReceiptFormatter.receipt(t));
        }
    }
}
