package paypulse.gui;

import paypulse.service.ServiceFactory;
import paypulse.service.UserService;

import javax.swing.*;
import java.awt.*;

/**
 * The start page of the Swing app: one button for each part of PayPulse.
 * All parts share ONE UserService, so an account created in Accounts can log in to Payments right away
 * (this also works in memory-only mode, where each program would otherwise have its own users).
 *
 * Run with --demo to create the demo users ravi@upi, priya@upi and bescom@upi if they are missing.
 */
public class GuiLauncher extends JFrame {

    private final UserService service;
    private MainFrame accountsFrame;                 // kept so a second click brings the same window forward
    private AdminFrame adminFrame;

    public GuiLauncher(UserService service) {
        super("PayPulse");
        this.service = service;
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JLabel title = new JLabel("PayPulse", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 28f));
        JLabel subtitle = new JLabel("UPI wallet simulator", SwingConstants.CENTER);

        JPanel header = new JPanel(new GridLayout(0, 1));
        header.setBorder(BorderFactory.createEmptyBorder(16, 16, 8, 16));
        header.add(title);
        header.add(subtitle);

        JPanel buttons = new JPanel(new GridLayout(0, 1, 10, 10));
        buttons.setBorder(BorderFactory.createEmptyBorder(8, 40, 8, 40));
        buttons.add(makeButton("Accounts", "Register, log in, add money", this::openAccounts));
        buttons.add(makeButton("Payments", "Send money, pay bills, history", this::openPayments));
        buttons.add(makeButton("Admin and Fraud", "Fraud flags and reports (admin password)", this::openAdmin));
        JButton exit = new JButton("Exit");
        exit.addActionListener(e -> dispose());
        buttons.add(exit);

        JLabel mode = new JLabel(service.isMemoryOnly()
                ? "  Mode: memory only (data is not saved)" : "  Mode: MySQL (data is saved)");

        add(header, BorderLayout.NORTH);
        add(buttons, BorderLayout.CENTER);
        add(mode, BorderLayout.SOUTH);
        setSize(420, 400);
        setLocationRelativeTo(null);
    }

    private static JButton makeButton(String text, String hint, Runnable action) {
        JButton button = new JButton("<html><center><b>" + text + "</b><br><small>" + hint + "</small></center></html>");
        button.addActionListener(e -> action.run());
        return button;
    }

    private void openAccounts() {
        if (accountsFrame == null || !accountsFrame.isDisplayable()) {
            accountsFrame = new MainFrame(service);
            accountsFrame.setDefaultCloseOperation(DISPOSE_ON_CLOSE);    // closing it must not close the whole app
            accountsFrame.setVisible(true);
        }
        accountsFrame.toFront();
    }

    private void openPayments() {
        PaymentGuiMain.openLogin();                  // asks for UPI ID and PIN, then opens the payment window
    }

    private void openAdmin() {
        if (adminFrame == null || !adminFrame.isDisplayable()) {
            adminFrame = new AdminFrame(service);       // shares the accounts, so the admin can freeze them
            adminFrame.setVisible(true);
        }
        adminFrame.toFront();
    }

    public static void main(String[] args) {
        // Database work first, on the main thread, before any window exists
        UserService service = ServiceFactory.create();
        ServiceFactory.startDailyResetThread(service);
        PaymentGuiMain.prepare(service, args.length > 0 && args[0].equals("--demo"));

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) { /* the default look and feel is fine */ }
            Thread.setDefaultUncaughtExceptionHandler((t, e) -> GuiMessages.error(null, "Unexpected error", e));
            new GuiLauncher(service).setVisible(true);
        });
    }
}
