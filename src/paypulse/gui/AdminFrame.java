package paypulse.gui;

import paypulse.model.FlaggedAccountsReport;
import paypulse.model.TopSendersReport;
import paypulse.service.UserService;

import javax.swing.*;
import java.awt.*;

// Admin window: login -> (Dashboard | Review Flags | Accounts | Top Senders | Flagged Accounts). CardLayout se screens badalte hain.
// Shared start page se kholne ke liye:  new AdminFrame(userService).setVisible(true);
public class AdminFrame extends JFrame {
    private static final String LOGIN = "login", DASH = "dashboard", REVIEW = "review", ACCOUNTS = "accounts",
            TOP = "top", FLAGGED = "flagged";

    private final AdminContext ctx;
    private final CardLayout cards = new CardLayout();
    private final JPanel center = new JPanel(cards);
    private final JPanel nav = new JPanel(new FlowLayout(FlowLayout.LEFT));
    private final ReportPanel topPanel, flaggedPanel;
    private final FlagReviewPanel reviewPanel;
    private final AccountFreezePanel accountPanel;

    /** Without the account service: freezing is switched off (the panel explains why). */
    public AdminFrame() {
        this(null);
    }

    public AdminFrame(UserService users) {
        super("PayPulse - Admin & Fraud Management");
        this.ctx = new AdminContext(users);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(900, 540);
        setLocationRelativeTo(null);

        // Reports hamesha ctx ke taaze data se banti hain
        topPanel = new ReportPanel("Top Senders Report",
                () -> new TopSendersReport(ctx.service.getCheckedTransactions(), 5));
        flaggedPanel = new ReportPanel("Flagged Accounts Report",
                () -> new FlaggedAccountsReport(ctx.service.flagsByPriority(), ctx.service.getFlaggedAccounts()));
        reviewPanel = new FlagReviewPanel(ctx);
        accountPanel = new AccountFreezePanel(ctx);

        center.add(new AdminLoginPanel(this::onLogin), LOGIN);
        center.add(new FraudDashboardPanel(ctx), DASH);
        center.add(reviewPanel, REVIEW);
        center.add(accountPanel, ACCOUNTS);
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
        addNav("Review Flags", () -> { cards.show(center, REVIEW); reviewPanel.refresh(); });
        addNav("Accounts", () -> { cards.show(center, ACCOUNTS); accountPanel.refresh(); });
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
