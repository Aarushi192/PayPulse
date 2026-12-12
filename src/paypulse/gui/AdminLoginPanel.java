package paypulse.gui;

import javax.swing.*;
import java.awt.*;

// Admin login screen
public class AdminLoginPanel extends JPanel {
    // LIMITATION (docs mein likhna): demo credentials hard-coded hain; future scope = users table se role check
    private static final String ADMIN_USER = "admin";
    private static final String ADMIN_PASS = "admin123";

    private final JTextField userField = new JTextField(15);
    private final JPasswordField passField = new JPasswordField(15);

    public AdminLoginPanel(Runnable onSuccess) {
        setLayout(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.anchor = GridBagConstraints.WEST;

        JLabel title = new JLabel("PayPulse Admin Login");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 20f));
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2; add(title, c);

        c.gridwidth = 1;
        c.gridy = 1; c.gridx = 0; add(new JLabel("Username"), c);
        c.gridx = 1; add(userField, c);
        c.gridy = 2; c.gridx = 0; add(new JLabel("Password"), c);
        c.gridx = 1; add(passField, c);

        JButton login = new JButton("Login");
        c.gridy = 3; c.gridx = 1; add(login, c);

        login.addActionListener(e -> {
            String u = userField.getText().trim();
            String p = new String(passField.getPassword());
            if (u.isEmpty() || p.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please enter both username and password.",
                        "Missing input", JOptionPane.WARNING_MESSAGE);
            } else if (u.equals(ADMIN_USER) && p.equals(ADMIN_PASS)) {
                passField.setText("");
                onSuccess.run();
            } else {
                JOptionPane.showMessageDialog(this, "Invalid username or password.Please try again.",
                        "Login failed", JOptionPane.ERROR_MESSAGE);
                passField.setText("");
            }
        });
    }

    public JTextField getUserField() { return userField; }
}
