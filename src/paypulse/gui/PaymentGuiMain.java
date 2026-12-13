package paypulse.gui;

import paypulse.exception.AccountLockedException;
import paypulse.exception.InvalidPinException;
import paypulse.exception.InvalidUPIException;
import paypulse.model.User;
import paypulse.repository.FraudFlagRepository;
import paypulse.service.FraudHub;
import paypulse.service.FraudMonitor;
import paypulse.service.ServiceFactory;
import paypulse.service.UserService;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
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
    private static boolean standalone = false;       // true when started by main(), false when opened from GuiLauncher
    private static boolean fraudCheckingStarted = false;

    /** What a successful login gives back. */
    private record Session(PaymentContext ctx, String warning) { }

    /** Starts the payment windows on their own. GuiLauncher is the shared start page. */
    public static void main(String[] args) {
        standalone = true;
        // Database work happens here on the main thread, before any window exists
        prepare(ServiceFactory.create(), args.length > 0 && args[0].equals("--demo"));
        SwingUtilities.invokeLater(() -> {
            Thread.setDefaultUncaughtExceptionHandler((t, e) -> GuiMessages.error(null, "Unexpected error", e));
            openLogin();
        });
    }

    /**
     * Gets ready to open the payment windows: demo users and the fraud checker.
     * Does database work, so call it before any window exists (not on the Swing thread).
     */
    public static void prepare(UserService userService, boolean demo) {
        service = userService;
        demoMode = service.isMemoryOnly() || demo;
        if (demoMode) {
            seedDemoUsers();
        }
        startFraudChecking();
    }

    /** Shows the login box; after a good login the payment window opens. Call on the Swing thread. */
    public static void openLogin() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) { /* the default look and feel is fine */ }
        promptLogin();
    }

    private static void seedDemoUsers() {
        String[][] demo = {{"ravi@upi", "Ravi", "1234", "50000"}, {"priya@upi", "Priya", "4321", "1000"},
                {"bescom@upi", "Bescom", "1111", "0"}};
        for (String[] d : demo) {
            try {
                User u = service.registerNew(d[0], d[1], d[2]);
                double start = Double.parseDouble(d[3]);
                if (start > 0) {                     // deposit() rejects 0
                    service.addMoney(u, start);
                }
            } catch (InvalidUPIException | InvalidPinException e) {
                // already registered: keep the existing account untouched
            }
        }
    }

    /** Fraud rules and the background monitor, so payments made here are checked like in the console program. */
    private static void startFraudChecking() {
        if (fraudCheckingStarted) {
            return;                                  // only one monitor thread, even if prepare() runs twice
        }
        fraudCheckingStarted = true;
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
            if (standalone) {
                System.exit(0);                      // from GuiLauncher, cancel just goes back to the launcher
            }
            return;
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