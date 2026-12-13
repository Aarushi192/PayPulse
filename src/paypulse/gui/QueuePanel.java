package paypulse.gui;

import paypulse.model.Transaction;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/** Person B: payments queued for later (sent in order after one PIN) and the people you paid most recently. */
public class QueuePanel extends JPanel {

    private final PaymentContext ctx;
    private final Runnable onLocked;
    private final DefaultTableModel queueModel = new DefaultTableModel(new String[]{"ID", "To", "Amount", "Note"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final DefaultListModel<String> recentModel = new DefaultListModel<>();
    private final JButton sendAll = new JButton("Send all queued...");
    private final JLabel countLabel = new JLabel(" ");

    public QueuePanel(PaymentContext ctx, Runnable onLocked) {
        this.ctx = ctx;
        this.onLocked = onLocked;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel queuePart = new JPanel(new BorderLayout(4, 4));
        queuePart.setBorder(BorderFactory.createTitledBorder("Queued payments (oldest is sent first)"));
        queuePart.add(new JScrollPane(new JTable(queueModel)), BorderLayout.CENTER);
        JPanel queueBottom = new JPanel(new BorderLayout());
        queueBottom.add(countLabel, BorderLayout.WEST);
        queueBottom.add(sendAll, BorderLayout.EAST);
        queuePart.add(queueBottom, BorderLayout.SOUTH);

        JPanel recentPart = new JPanel(new BorderLayout());
        recentPart.setBorder(BorderFactory.createTitledBorder("Recent receivers (latest first)"));
        recentPart.add(new JScrollPane(new JList<>(recentModel)), BorderLayout.CENTER);
        recentPart.setPreferredSize(new Dimension(240, 100));

        add(queuePart, BorderLayout.CENTER);
        add(recentPart, BorderLayout.EAST);

        sendAll.addActionListener(e -> sendQueued());
        ctx.addListener(this::refresh);
        refresh();
    }

    private void refresh() {
        queueModel.setRowCount(0);
        List<Transaction> waiting = ctx.history.pendingList();
        for (Transaction t : waiting) {
            queueModel.addRow(new Object[]{t.getId(), t.getReceiverUpi(), String.format("%.2f", t.getAmount()), t.getNote()});
        }
        countLabel.setText(waiting.size() + " payment(s) waiting");
        recentModel.clear();
        for (String upi : ctx.history.recentReceivers(5)) {
            recentModel.addElement(upi);
        }
        sendAll.setEnabled(!ctx.isBusy() && !waiting.isEmpty());
    }

    /** One PIN confirms the whole queue (like the console menu), then the payments are sent one by one. */
    private void sendQueued() {
        int count = ctx.history.pendingCount();
        if (count == 0) {
            return;
        }
        if (PinPrompt.confirm(this, ctx, count + " queued payment(s) are ready to send.", onLocked)) {
            PaymentRunner.run(this, ctx, ctx.history::nextPending);
        }
    }
}
