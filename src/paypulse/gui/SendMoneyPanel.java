package paypulse.gui;

import paypulse.model.P2PTransaction;
import paypulse.model.Transaction;

import javax.swing.*;
import java.awt.*;

/** Person B: the Send money form (receiver, amount, optional message), then PIN confirmation. */
public class SendMoneyPanel extends JPanel {

    private static final String RECENT_HINT = "Recent receivers...";

    private final PaymentContext ctx;
    private final Runnable onLocked;
    private final JTextField receiverField = new JTextField(20);
    private final JComboBox<String> recentBox = new JComboBox<>();
    private final JTextField amountField = new JTextField(10);
    private final JTextField messageField = new JTextField(20);
    private final JButton sendButton = new JButton("Send money");
    private final JButton queueButton = new JButton("Queue for later");
    private boolean refreshing = false;

    public SendMoneyPanel(PaymentContext ctx, Runnable onLocked) {
        this.ctx = ctx;
        this.onLocked = onLocked;
        setLayout(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.anchor = GridBagConstraints.WEST;

        JLabel title = new JLabel("Send money");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        c.gridx = 0; c.gridy = 0; c.gridwidth = 3; add(title, c);

        c.gridwidth = 1;
        c.gridy = 1; c.gridx = 0; add(new JLabel("Receiver UPI ID"), c);
        c.gridx = 1; add(receiverField, c);
        c.gridx = 2; add(recentBox, c);

        c.gridy = 2; c.gridx = 0; add(new JLabel("Amount (Rs.)"), c);
        c.gridx = 1; add(amountField, c);

        c.gridy = 3; c.gridx = 0; add(new JLabel("Message (optional)"), c);
        c.gridx = 1; c.gridwidth = 2; add(messageField, c);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        buttons.add(sendButton);
        buttons.add(queueButton);
        c.gridy = 4; c.gridx = 1; c.gridwidth = 2; add(buttons, c);

        recentBox.addActionListener(e -> {
            if (!refreshing && recentBox.getSelectedIndex() > 0) {
                receiverField.setText((String) recentBox.getSelectedItem());
                amountField.requestFocusInWindow();
            }
        });
        sendButton.addActionListener(e -> send());
        queueButton.addActionListener(e -> queue());

        ctx.addListener(this::refresh);
        refresh();
    }

    /** Called whenever payments change: refill the recent-receivers list and enable or disable the buttons. */
    private void refresh() {
        refreshing = true;
        recentBox.removeAllItems();
        recentBox.addItem(RECENT_HINT);
        for (String upi : ctx.history.recentReceivers(5)) {
            recentBox.addItem(upi);
        }
        refreshing = false;
        sendButton.setEnabled(!ctx.isBusy());
        queueButton.setEnabled(!ctx.isBusy());
    }

    /** Checks the form and builds the payment. Returns null (after showing why) if something is wrong. */
    private Transaction buildPayment() {
        String receiver = FormChecks.receiver(this, ctx, receiverField);
        if (receiver == null) {
            return null;
        }
        Double amount = FormChecks.amount(this, amountField);
        if (amount == null) {
            return null;
        }
        return new P2PTransaction(ctx.sender.getUpiId(), receiver, amount, messageField.getText().trim());
    }

    private void send() {
        Transaction t = buildPayment();
        if (t == null || !PinPrompt.confirm(this, ctx, PinPrompt.summary(ctx, t), onLocked)) {
            return;
        }
        clearForm();
        PaymentRunner.runOne(this, ctx, t);
    }

    private void queue() {
        Transaction t = buildPayment();
        if (t == null) {
            return;
        }
        ctx.history.queuePending(t);
        clearForm();
        ctx.fireChanged();
        GuiMessages.info(this, "Queued", "Payment queued. Payments waiting: " + ctx.history.pendingCount()
                + "\nSend them from the \"Queue & Recent\" tab.");
    }

    private void clearForm() {
        receiverField.setText("");
        amountField.setText("");
        messageField.setText("");
    }
}
