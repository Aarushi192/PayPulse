package paypulse.gui;

import paypulse.model.FlaggedAccountsReport;
import paypulse.model.TopSendersReport;

import javax.swing.*;
import java.awt.*;

// Admin window: login -> (Dashboard | Top Senders | Flagged Accounts). CardLayout se screens badalte hain.
// Team ke shared GuiMain se kholne ke liye:  new AdminFrame().setVisible(true);
public class AdminFrame extends JFrame {
    private static final String LOGIN = "login", DASH = "dashboard", TOP = "top", FLAGGED = "flagged";

    private final AdminContext ctx = new AdminContext();
    private final CardLayout cards = new CardLayout();
    private final JPanel center = new JPanel(cards);
    private final JPanel nav = new JPanel(new FlowLayout(FlowLayout.LEFT));
    private ReportPanel topPanel, flaggedPanel;

    public AdminFrame() {
        super("PayPulse - Admin & Fraud Management");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(820, 520);
        setLocationRelativeTo(null);

        // Reports hamesha ctx ke taaza data se banti hain
        topPanel = new ReportPanel("Top Senders Report",
                () -> new TopSendersReport(ctx.service.getCheckedTransactions(), 5));
        flaggedPanel = new ReportPanel("Flagged Accounts Report",
                () -> new FlaggedAccountsReport(ctx.service.flagsByPriority(), ctx.service.getFlaggedAccounts()));

        center.add(new AdminLoginPanel(this::onLogin), LOGIN);
        center.add(new FraudDashboardPanel(ctx), DASH);
        center.add(topPanel, TOP);
        center.add(flaggedPanel, FLAGGED);

        buildNav();
        nav.setVisible(false);              // login se pehle navigation chhupa rahega
        add(nav, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        cards.show(center, LOGIN);
    }

    private void buildNav() {
        addNav("Dashboard", () -> cards.show(center, DASH));
        addNav("Top Senders", () -> { cards.show(center, TOP); topPanel.generate(); });
        addNav("Flagged Accounts", () -> { cards.show(center, FLAGGED); flaggedPanel.generate(); });
        addNav("Logout", () -> { nav.setVisible(false); cards.show(center, LOGIN); });
    }

    private void addNav(String text, Runnable action) {
        JButton b = new JButton(text);
        b.addActionListener(e -> action.run());
        nav.add(b);
    }

    private void onLogin() {
        nav.setVisible(true);
        cards.show(center, DASH);
    }
}
