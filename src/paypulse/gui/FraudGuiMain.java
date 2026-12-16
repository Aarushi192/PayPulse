package paypulse.gui;

import paypulse.service.ServiceFactory;
import paypulse.service.UserService;

import javax.swing.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

// Standalone entry point sirf apne admin screens test karne ke liye.
// Team ka shared GuiMain alag hoga; wahan se AdminFrame khulega.
public class FraudGuiMain {
    public static void main(String[] args) {
        // Accounts load from MySQL (or memory-only) before any window opens, so freezing works here too
        UserService users = ServiceFactory.create();

        // Swing ka saara kaam EDT (Event Dispatch Thread) par hona chahiye
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) { /* default look and feel chalega */ }

            Thread.setDefaultUncaughtExceptionHandler((t, e) ->
                    JOptionPane.showMessageDialog(null, "Unexpected error: " + e.getMessage(),
                            "Error", JOptionPane.ERROR_MESSAGE));

            AdminFrame frame = new AdminFrame(users);
            frame.addWindowListener(new WindowAdapter() {
                @Override public void windowClosed(WindowEvent e) { System.exit(0); }
            });
            frame.setVisible(true);
        });
    }
}
