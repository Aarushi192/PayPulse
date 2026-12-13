package paypulse.gui;

import paypulse.service.ServiceFactory;
import paypulse.service.UserService;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;

/** Entry point of the Swing account app. It reuses the same UserService as the console menu. */
public class AccountGui {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (ClassNotFoundException | InstantiationException | IllegalAccessException
                 | UnsupportedLookAndFeelException e) {
            // keep Swing's default look
        }
        UserService service = ServiceFactory.create();
        ServiceFactory.startDailyResetThread(service);
        SwingUtilities.invokeLater(() -> new MainFrame(service).setVisible(true));
    }
}