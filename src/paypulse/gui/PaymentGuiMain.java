package paypulse.gui;

import paypulse.exception.AccountLockedException;
import paypulse.exception.InvalidPinException;
import paypulse.exception.InvalidUPIException;
import paypulse.model.User;
import paypulse.repository.FraudFlagRepository;
import paypulse.repository.UserRepository;
import paypulse.service.FraudHub;
import paypulse.service.FraudMonitor;
import paypulse.service.UserService;
import paypulse.util.DBConnection;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.ExecutionException;

/**
 * Person B: start the payment window.
 * Run with no arguments to use whatever users already exist (MySQL, or demo users if there is no database).
 * Run with --demo to also create the demo users ravi@upi, priya@upi and bescom@upi if they are missing.
 */
public class PaymentGuiMain {

    private static final String RULES_FILE = "rules.txt";
    private static final String FRAUD_LOG = "fraud_log.txt";
    private static final String DEMO_HINT = "<html>Demo accounts:<br>ravi@upi / 1234 &nbsp; priya@upi / 4321 &nbsp; bescom@upi / 1111</html>";

    private static UserService service;
    private static boolean demoMode;

    /** What a successful login gives back. */
    private record Session(PaymentContext ctx, String warning) { }

    public static void main(String[] args) {
        // Database work happens here on the main thread, before any window exists
        service = startUserService();
        demoMode = service.isMemoryOnly() || (args.length > 0 && args[0].equals("--demo"));
        if (demoMode) {
            seedDemoUsers();
        }
        startFraudChecking();

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) { /* the default look and feel is fine */ }
            Thread.setDefaultUncaughtExceptionHandler((t, e) ->
                    GuiMessages.error(null, "Unexpected error", e));
            promptLogin();
        });
    }

    // ---------------- Start-up (same idea as Main) ----------------
    private static UserService startUserService() {
        try (Connection con = DBConnection.getConnection()) {
            UserService s = new UserService(new UserRepository());
            System.out.println("Connected to the database. Loaded " + s.loadFromDatabase() + " user(s).");
            return s;
        } catch (SQLException | IllegalStateException e) {
            System.out.println("Database not available (" + e.getMessage() + "). MEMORY-ONLY mode.");
            return new UserService();
        }
    }

    private static void seedDemoUsers() {
        String[][] demo = {{"ravi@upi", "Ravi", "1234", "50000"}, {"priya@upi", "Priya", "4321", "1000"},
                {"bescom@upi", "Bescom", "1111", "0"}};
        for (String[] d : demo) {
            try {
                User u = service.registerNew(d[0], d[1], d[2]);
                service.addMoney(u, Double.parseDouble(d[3]));
            } catch (InvalidUPIException | InvalidPinException e) {
                // already registered: keep the existing account untouched
            }
        }
    }

    /** Fraud rules and the background monitor, so payments made here are checked like in the console program. */
    private static void startFraudChecking() {
        if (new File(RULES_FILE).exists()) {
            try {
                FraudHub.SERVICE.loadThresholds(RULES_FILE);
            } catch (Exception e) {
                System.out.println("Could not load " + RULES_FILE + ": " + e.getMessage());
            }
        }
        FraudHub.SERVICE.setLogPath(FRAUD_LOG);
        FraudFlagRepository repository = service.isMemoryOnly() ? null : new FraudFlagRepository();
        Thread monitor = new Thread(new FraudMonitor(FraudHub.INBOX, FraudHub.SERVICE, false, repository), "fraud-monitor");
        monitor.setDaemon(true);
        monitor.start();
    }

    // ---------------- Login ----------------
    private static void promptLogin() {
        JTextField upiField = new JTextField(16);
        JPasswordField pinField = new JPasswordField(16);
        JPanel panel = new JPanel(new GridLayout(0, 1, 4, 4));
        panel.add(new JLabel("UPI ID"));
        panel.add(upiField);
        panel.add(new JLabel("UPI PIN"));
        panel.add(pinField);
        if (demoMode) {
            panel.add(new JLabel(DEMO_HINT));
        }
        int choice = JOptionPane.showConfirmDialog(null, panel, "PayPulse - Payments login",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            System.exit(0);
        }
        login(upiField.getText().trim(), new String(pinField.getPassword()).trim());
    }

    /** Logging in and loading the old payments touch MySQL, so they run in a SwingWorker. */
    private static void login(String upi, String pin) {
        new SwingWorker<Session, Void>() {
            @Override
            protected Session doInBackground() throws Exception {
                User user = service.login(upi, pin);
                PaymentContext ctx = new PaymentContext(service, user);
                return new Session(ctx, ctx.loadEarlierPayments());
            }

            @Override
            protected void done() {
                try {
                    openWindow(get());
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    boolean expected = cause instanceof InvalidUPIException
                            || cause instanceof InvalidPinException || cause instanceof AccountLockedException;
                    GuiMessages.error(null, expected ? "Login failed" : "Unexpected error", cause);
                    promptLogin();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private static void openWindow(Session session) {
        PaymentFrame frame = new PaymentFrame(session.ctx());
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                promptLogin();                       // log out: back to the login box
            }
        });
        frame.setVisible(true);
        if (session.warning() != null) {
            GuiMessages.warning(frame, "Stored payments", session.warning());
        }
    }
}
