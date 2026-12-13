package paypulse.gui;

import paypulse.model.BillPayment;
import paypulse.model.Transaction;

import javax.swing.*;
import java.awt.*;

/** Person B: the Pay a bill form (biller, amount, what the bill is for). A 1% fee (maximum 20) is added. */
public class BillPaymentPanel extends JPanel {

    private final PaymentContext ctx;
    private final Runnable onLocked;
    private final JTextField billerField = new JTextField(20);
    private final JTextField amountField = new JTextField(10);
    private final JTextField billForField = new JTextField(20);
    private final JButton payButton = new JButton("Pay bill");

    public BillPaymentPanel(PaymentContext ctx, Runnable onLocked) {
        this.ctx = ctx;
        this.onLocked = onLocked;
        setLayout(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.anchor = GridBagConstraints.WEST;

        JLabel title = new JLabel("Pay a bill");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2; add(title, c);

        c.gridwidth = 1;
        c.gridy = 1; c.gridx = 0; add(new JLabel("Biller UPI ID"), c);
        c.gridx = 1; add(billerField, c);
        c.gridy = 2; c.gridx = 0; add(new JLabel("Amount (Rs.)"), c);
        c.gridx = 1; add(amountField, c);
        c.gridy = 3; c.gridx = 0; add(new JLabel("Bill for"), c);
        c.gridx = 1; add(billForField, c);
        c.gridy = 4; c.gridx = 1; add(payButton, c);
        c.gridy = 5; add(new JLabel("Example: bescom@upi, Electricity. The fee is shown before you confirm."), c);

        payButton.addActionListener(e -> pay());
        ctx.addListener(() -> payButton.setEnabled(!ctx.isBusy()));
    }

    private void pay() {
        String biller = FormChecks.receiver(this, ctx, billerField);
        if (biller == null) {
            return;
        }
        Double amount = FormChecks.amount(this, amountField);
        if (amount == null) {
            return;
        }
        String billFor = billForField.getText().trim();
        if (billFor.isEmpty()) {
            GuiMessages.warning(this, "Missing detail", "Please say what the bill is for (for example Electricity).");
            billForField.requestFocusInWindow();
            return;
        }
        Transaction bill = new BillPayment(ctx.sender.getUpiId(), biller, amount, billFor);
        if (!PinPrompt.confirm(this, ctx, PinPrompt.summary(ctx, bill), onLocked)) {
            return;
        }
        billerField.setText("");
        amountField.setText("");
        billForField.setText("");
        PaymentRunner.runOne(this, ctx, bill);
    }
}
