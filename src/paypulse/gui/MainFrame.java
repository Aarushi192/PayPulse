package paypulse.gui;

import paypulse.model.User;
import paypulse.service.UserService;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.CardLayout;

/** The one window of the account app. It swaps between screens with a CardLayout. */
public class MainFrame extends JFrame {

    private static final String LOGIN = "login";
    private static final String REGISTER = "register";
    private static final String ACCOUNT = "account";

    private final UserService service;
    private final CardLayout cards = new CardLayout();
    private final JPanel screens = new JPanel(cards);
    private final LoginPanel loginPanel = new LoginPanel(this);
    private final AccountPanel accountPanel = new AccountPanel(this);

    public MainFrame(UserService service) {
        super("PayPulse - Accounts");
        this.service = service;

        screens.add(loginPanel, LOGIN);
        screens.add(new RegisterPanel(this), REGISTER);
        screens.add(accountPanel, ACCOUNT);

        JLabel status = new JLabel(service.isMemoryOnly()
                ? "  Mode: memory only (data is not saved)" : "  Mode: MySQL (data is saved)");
        add(screens, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);
        setJMenuBar(buildMenuBar());

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(560, 420);
        setLocationRelativeTo(null);
    }

    UserService getService() {
        return service;
    }

    void showLogin() {
        loginPanel.clear();
        cards.show(screens, LOGIN);
    }

    void showRegister() {
        cards.show(screens, REGISTER);
    }

    void showAccount(User user) {
        accountPanel.setUser(user);
        cards.show(screens, ACCOUNT);
    }

    private JMenuBar buildMenuBar() {
        JMenuItem importItem = new JMenuItem("Import users from CSV...");
        importItem.addActionListener(e -> new ImportDialog(this, service).setVisible(true));
        JMenuItem reportsItem = new JMenuItem("Account reports...");
        reportsItem.addActionListener(e -> new ReportsDialog(this, service).setVisible(true));
        JMenuItem exitItem = new JMenuItem("Exit");
        exitItem.addActionListener(e -> dispose());

        JMenu menu = new JMenu("Tools");
        menu.add(importItem);
        menu.add(reportsItem);
        menu.addSeparator();
        menu.add(exitItem);
        JMenuBar bar = new JMenuBar();
        bar.add(menu);
        return bar;
    }
}