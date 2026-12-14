package paypulse.gui;

import paypulse.model.User;

import javax.swing.*;
import java.awt.*;

/**
 * Person B: the payment window. It has one tab per screen and shares one PaymentContext.
 * To open it from the team's shared GUI main: new PaymentFrame(ctx).setVisible(true);
 */
public class PaymentFrame extends JFrame {

    private static final String SAVINGS_TAB = "Savings wallet";

    private final PaymentContext ctx;
    private final JLabel balanceLabel = new JLabel();
    private final JLabel savingsLabel = new JLabel();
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
        tabs.addTab(SAVINGS_TAB, new SavingsPanel(ctx, onLocked));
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
        JButton logout = new JButton("Log out");
        logout.addActionListener(e -> dispose());

        JPanel savingsBlock = statBlock("Savings", savingsLabel);      // click it to open the savings wallet
        savingsBlock.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        savingsBlock.setToolTipText("Open your savings wallet");
        savingsBlock.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                showTab(SAVINGS_TAB);
            }
        });

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        right.add(statBlock("Balance", balanceLabel));
        right.add(savingsBlock);
        right.add(logout);
        header.add(who, BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    /** A small caption above a bold value, with a thin line on the left, so the two amounts read as a pair. */
    private static JPanel statBlock(String caption, JLabel value) {
        JLabel small = new JLabel(caption);
        small.setFont(small.getFont().deriveFont(Font.PLAIN, 11f));
        small.setForeground(Color.GRAY);
        value.setFont(value.getFont().deriveFont(Font.BOLD, 15f));
        JPanel block = new JPanel(new GridLayout(2, 1, 0, 0));
        block.setOpaque(false);
        block.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 2, 0, 0, Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(0, 8, 0, 0)));
        block.add(small);
        block.add(value);
        return block;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bar.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Color.LIGHT_GRAY));
        bar.add(statusLabel);
        return bar;
    }

    private void refreshHeader() {
        balanceLabel.setText(String.format("Rs. %.2f", ctx.sender.getBalance()));
        savingsLabel.setText(String.format("Rs. %.2f", ctx.sender.getSavings()));
        statusLabel.setText(ctx.getStatus());
    }

    /** Selects the tab with this title (for example "Savings"). Does nothing if title is null or unknown. */
    public void showTab(String title) {
        if (title == null) {
            return;
        }
        int index = tabs.indexOfTab(title);
        if (index >= 0) {
            tabs.setSelectedIndex(index);
        }
    }

    /** Shows the Receipt tab for one payment (used when a History row is double-clicked). */
    private void openReceipt(int id) {
        receiptPanel.showReceipt(id);
        tabs.setSelectedComponent(receiptPanel);
    }
}