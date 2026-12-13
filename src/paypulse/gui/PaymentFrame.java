package paypulse.gui;

import paypulse.model.User;

import javax.swing.*;
import java.awt.*;

/**
 * Person B: the payment window. It has one tab per screen and shares one PaymentContext.
 * To open it from the team's shared GUI main: new PaymentFrame(ctx).setVisible(true);
 */
public class PaymentFrame extends JFrame {

    private final PaymentContext ctx;
    private final JLabel balanceLabel = new JLabel();
    private final JLabel statusLabel = new JLabel();
    private final JTabbedPane tabs = new JTabbedPane();
    private final ReceiptPanel receiptPanel;

    public PaymentFrame(PaymentContext ctx) {
        super("PayPulse - Payments");
        this.ctx = ctx;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(900, 560);
        setLocationRelativeTo(null);

        Runnable onLocked = this::dispose;                 // a locked account is logged out
        receiptPanel = new ReceiptPanel(ctx);

        tabs.addTab("Send money", new SendMoneyPanel(ctx, onLocked));
        tabs.addTab("Pay bill", new BillPaymentPanel(ctx, onLocked));
        tabs.addTab("History", new HistoryPanel(ctx, this::openReceipt));
        tabs.addTab("Receipt", receiptPanel);
        tabs.addTab("Statistics", new StatisticsPanel(ctx));
        tabs.addTab("Queue & Recent", new QueuePanel(ctx, onLocked));

        add(buildHeader(), BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        ctx.addListener(this::refreshHeader);
        refreshHeader();
    }

    private JPanel buildHeader() {
        User me = ctx.sender;
        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        JLabel who = new JLabel("Welcome, " + me.getName() + "  (" + me.getMaskedUpi() + ")");
        who.setFont(who.getFont().deriveFont(Font.BOLD, 15f));
        balanceLabel.setFont(balanceLabel.getFont().deriveFont(Font.BOLD, 15f));
        JButton logout = new JButton("Log out");
        logout.addActionListener(e -> dispose());
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        right.add(balanceLabel);
        right.add(logout);
        header.add(who, BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bar.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Color.LIGHT_GRAY));
        bar.add(statusLabel);
        return bar;
    }

    private void refreshHeader() {
        balanceLabel.setText(String.format("Balance: Rs. %.2f", ctx.sender.getBalance()));
        statusLabel.setText(ctx.getStatus());
    }

    /** Shows the Receipt tab for one payment (used when a History row is double-clicked). */
    private void openReceipt(int id) {
        receiptPanel.showReceipt(id);
        tabs.setSelectedComponent(receiptPanel);
    }
}
