package paypulse.gui;

import paypulse.model.SavingsTransfer;
import paypulse.model.User;
import paypulse.service.PaymentResult;

import javax.swing.*;
import java.awt.*;

/**
 * Person B: the savings wallet. Money here is still the user's, but it cannot be spent until it is
 * moved back. Any amount can be added or withdrawn at any time; each move asks for the PIN.
 */
public class SavingsPanel extends JPanel {

    private final PaymentContext ctx;
    private final Runnable onLocked;
    private final JLabel spendable = new JLabel();
    private final JLabel saved = new JLabel();
    private final JLabel total = new JLabel();
    private final JTextField amountField = new JTextField(10);
    private final JButton addButton = new JButton("Add to savings");
    private final JButton withdrawButton = new JButton("Withdraw to balance");

    public SavingsPanel(PaymentContext ctx, Runnable onLocked) {
        this.ctx = ctx;
        this.onLocked = onLocked;
        setLayout(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.anchor = GridBagConstraints.WEST;

        JLabel title = new JLabel("Savings wallet");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2; add(title, c);

        c.gridwidth = 1;
        addRow(c, 1, "Spendable balance", spendable);
        addRow(c, 2, "In savings (cannot be spent)", saved);
        addRow(c, 3, "Total money", total);

        c.gridy = 4; c.gridx = 0; add(new JLabel("Amount (Rs.)"), c);
        c.gridx = 1; add(amountField, c);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        buttons.add(addButton);
        buttons.add(withdrawButton);
        c.gridy = 5; c.gridx = 1; add(buttons, c);

        JLabel hint = new JLabel("<html>Money in savings is kept apart from your spendable balance, so payments cannot use it.<br>"
                + "Add or withdraw any amount, any time. There is no fee.</html>");
        c.gridy = 6; c.gridx = 0; c.gridwidth = 2; add(hint, c);

        addButton.addActionListener(e -> move(true));
        withdrawButton.addActionListener(e -> move(false));

        ctx.addListener(this::refresh);
        refresh();
    }

    private void addRow(GridBagConstraints c, int row, String label, JLabel value) {
        JLabel name = new JLabel(label);
        name.setFont(name.getFont().deriveFont(Font.BOLD));
        value.setFont(value.getFont().deriveFont(15f));
        c.gridy = row; c.gridx = 0; add(name, c);
        c.gridx = 1; add(value, c);
    }

    private void refresh() {
        User me = ctx.sender;
        spendable.setText(String.format("Rs. %.2f", me.getBalance()));
        saved.setText(String.format("Rs. %.2f", me.getSavings()));
        total.setText(String.format("Rs. %.2f", me.getBalance() + me.getSavings()));
        addButton.setEnabled(!ctx.isBusy());
        withdrawButton.setEnabled(!ctx.isBusy());
    }

    private void move(boolean toSavings) {
        Double amount = FormChecks.amount(this, amountField);
        if (amount == null) {
            return;
        }
        String summary = String.format(toSavings ? "Move %.2f from your balance to savings"
                : "Move %.2f from savings back to your balance", amount);
        if (!PinPrompt.confirm(this, ctx, summary, onLocked)) {
            return;
        }
        amountField.setText("");
        SavingsTransfer t = new SavingsTransfer(ctx.sender.getUpiId(), amount, toSavings);
        ctx.setBusy(true, "Moving money...");
        new SwingWorker<PaymentResult, Void>() {
            @Override
            protected PaymentResult doInBackground() {
                return ctx.processor.executeSavings(t);          // database work off the Swing thread
            }

            @Override
            protected void done() {
                PaymentResult r;
                try {
                    r = get();
                } catch (Exception e) {
                    ctx.setBusy(false, "Savings move failed");
                    GuiMessages.error(SavingsPanel.this, "Savings error", e);
                    return;
                }
                ctx.setBusy(false, r.message());
                if (r.success()) {
                    GuiMessages.info(SavingsPanel.this, "Savings",
                            String.format("%s%nSpendable: Rs. %.2f   Savings: Rs. %.2f", r.message(),
                                    ctx.sender.getBalance(), ctx.sender.getSavings()));
                } else {
                    GuiMessages.error(SavingsPanel.this, "Savings", r.message());
                }
                if (r.saveError() != null) {
                    GuiMessages.warning(SavingsPanel.this, "Database problem", r.saveError());
                }
            }
        }.execute();
    }
}
