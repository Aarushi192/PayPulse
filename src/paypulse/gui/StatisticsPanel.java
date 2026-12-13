package paypulse.gui;

import paypulse.model.Transaction;
import paypulse.service.PaymentAnalytics;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;
import java.util.Map;

/** Person B: payment statistics (worked out by PaymentAnalytics with streams) and the monthly spend table. */
public class StatisticsPanel extends JPanel {

    private final PaymentContext ctx;
    private final JLabel totalSent = new JLabel();
    private final JLabel fees = new JLabel();
    private final JLabel average = new JLabel();
    private final JLabel biggest = new JLabel();
    private final JLabel byType = new JLabel();
    private final JLabel outcome = new JLabel();
    private final DefaultTableModel receiverModel = new DefaultTableModel(new String[]{"Receiver", "Total sent"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTextArea spendArea = new JTextArea(8, 40);

    public StatisticsPanel(PaymentContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel summary = new JPanel(new GridLayout(0, 2, 8, 4));
        summary.setBorder(BorderFactory.createTitledBorder("Summary"));
        addRow(summary, "Total sent", totalSent);
        addRow(summary, "Fees paid", fees);
        addRow(summary, "Average amount", average);
        addRow(summary, "Biggest payment", biggest);
        addRow(summary, "Payments by type", byType);
        addRow(summary, "Successful / other", outcome);
        add(summary, BorderLayout.NORTH);

        JTable receivers = new JTable(receiverModel);
        JScrollPane receiverScroll = new JScrollPane(receivers);
        receiverScroll.setBorder(BorderFactory.createTitledBorder("Sent per receiver"));

        spendArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        spendArea.setEditable(false);
        JScrollPane spendScroll = new JScrollPane(spendArea);
        spendScroll.setBorder(BorderFactory.createTitledBorder("Monthly spend table (this session)"));

        receiverScroll.setPreferredSize(new Dimension(260, 100));
        JPanel lower = new JPanel(new BorderLayout(8, 8));
        lower.add(receiverScroll, BorderLayout.WEST);
        lower.add(spendScroll, BorderLayout.CENTER);
        add(lower, BorderLayout.CENTER);

        ctx.addListener(this::refresh);
        refresh();
    }

    private static void addRow(JPanel panel, String label, JLabel value) {
        JLabel name = new JLabel(label);
        name.setFont(name.getFont().deriveFont(Font.BOLD));
        panel.add(name);
        panel.add(value);
    }

    private void refresh() {
        List<Transaction> all = ctx.history.sentBy(ctx.sender.getUpiId());     // received payments are not money sent
        receiverModel.setRowCount(0);
        spendArea.setText(ctx.spendTable.render());
        spendArea.setCaretPosition(0);
        if (all.isEmpty()) {
            for (JLabel l : new JLabel[]{totalSent, fees, average, biggest, byType, outcome}) {
                l.setText("-");
            }
            return;
        }
        PaymentAnalytics stats = new PaymentAnalytics(all);
        totalSent.setText(String.format("%.2f", stats.totalSent()));
        fees.setText(String.format("%.2f", stats.totalFees()));
        average.setText(String.format("%.2f", stats.averageAmount().orElse(0)));
        biggest.setText(stats.biggest().map(Transaction::toString).orElse("none"));
        byType.setText(stats.countByType().toString());
        Map<Boolean, Long> split = stats.successVersusOthers();
        outcome.setText(split.getOrDefault(true, 0L) + " successful / " + split.getOrDefault(false, 0L) + " other");
        for (Map.Entry<String, Double> e : stats.sentPerReceiver().entrySet()) {
            receiverModel.addRow(new Object[]{e.getKey(), String.format("%.2f", e.getValue())});
        }
    }
}
