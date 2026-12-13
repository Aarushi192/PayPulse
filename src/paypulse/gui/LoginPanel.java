package paypulse.gui;

import paypulse.exception.AccountLockedException;
import paypulse.exception.InvalidPinException;
import paypulse.exception.InvalidUPIException;
import paypulse.model.User;
import paypulse.util.ValidationUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.GridBagLayout;

/** Login screen: UPI ID and PIN. */
class LoginPanel extends JPanel {

    private final MainFrame frame;
    private final JTextField upiField = new JTextField(18);
    private final JPasswordField pinField = new JPasswordField(18);

    LoginPanel(MainFrame frame) {
        super(new BorderLayout(10, 10));
        this.frame = frame;
        setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));

        add(GuiUtil.heading("Login"), BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        GuiUtil.addRow(form, 0, "UPI ID:", upiField);
        GuiUtil.addRow(form, 1, "PIN:", pinField);
        add(form, BorderLayout.CENTER);

        JButton login = new JButton("Login");
        JButton register = new JButton("Create account");
        login.addActionListener(e -> doLogin());
        pinField.addActionListener(e -> doLogin());               // Enter key also logs in
        register.addActionListener(e -> frame.showRegister());
        add(GuiUtil.buttonRow(login, register), BorderLayout.SOUTH);
    }

    void clear() {
        upiField.setText("");
        pinField.setText("");
    }

    private void doLogin() {
        try {
            String pin = ValidationUtil.parsePin(new String(pinField.getPassword()));
            User user = frame.getService().login(upiField.getText().trim(), pin);
            clear();
            frame.showAccount(user);
        } catch (InvalidUPIException | InvalidPinException e) {
            GuiUtil.error(this, e.getMessage());
        } catch (AccountLockedException e) {
            GuiUtil.error(this, "LOCKED: " + e.getMessage());
        } catch (IllegalStateException e) {
            GuiUtil.error(this, "Database problem: " + e.getMessage());
        }
    }
}