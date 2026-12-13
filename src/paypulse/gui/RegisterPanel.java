package paypulse.gui;

import paypulse.exception.InvalidPinException;
import paypulse.exception.InvalidUPIException;
import paypulse.model.User;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.GridBagLayout;

/** Registration screen: UPI ID, full name and a 4-digit PIN. All checks happen in UserService. */
class RegisterPanel extends JPanel {

    private final MainFrame frame;
    private final JTextField upiField = new JTextField(18);
    private final JTextField nameField = new JTextField(18);
    private final JPasswordField pinField = new JPasswordField(18);

    RegisterPanel(MainFrame frame) {
        super(new BorderLayout(10, 10));
        this.frame = frame;
        setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));

        add(GuiUtil.heading("Create account"), BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        GuiUtil.addRow(form, 0, "UPI ID (e.g. ravi@upi):", upiField);
        GuiUtil.addRow(form, 1, "Full name:", nameField);
        GuiUtil.addRow(form, 2, "4-digit PIN:", pinField);
        add(form, BorderLayout.CENTER);

        JButton register = new JButton("Register");
        JButton back = new JButton("Back to login");
        register.addActionListener(e -> doRegister());
        back.addActionListener(e -> frame.showLogin());
        add(GuiUtil.buttonRow(register, back), BorderLayout.SOUTH);
    }

    private void doRegister() {
        try {
            User user = frame.getService().registerNew(
                    upiField.getText().trim(), nameField.getText(), new String(pinField.getPassword()));
            GuiUtil.info(this, "Registered " + user.getName() + " as " + user.getMaskedUpi());
            upiField.setText("");
            nameField.setText("");
            pinField.setText("");
            frame.showLogin();
        } catch (InvalidUPIException | InvalidPinException | IllegalArgumentException e) {
            GuiUtil.error(this, e.getMessage());
        } catch (IllegalStateException e) {
            GuiUtil.error(this, "Database problem: " + e.getMessage());
        }
    }
}