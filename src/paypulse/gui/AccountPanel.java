package paypulse.gui;

import paypulse.exception.InvalidUPIException;
import paypulse.exception.InvalidPinException;
import paypulse.exception.AccountLockedException;
import paypulse.model.User;
import paypulse.util.ValidationUtil;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.JPasswordField;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridBagLayout;

/** Screens shown after login. */
class AccountPanel extends JPanel {

    private final MainFrame frame;
    private final JLabel welcome = new JLabel();
    private final JTabbedPane tabs = new JTabbedPane();

    private final DetailsTab details = new DetailsTab();
    private final AddMoneyTab addMoney = new AddMoneyTab();
    private final ContactsTab contacts = new ContactsTab();
    private final ChangePinTab changePin = new ChangePinTab();

    private User user;

    AccountPanel(MainFrame frame) {
        super(new BorderLayout(8, 8));
        this.frame = frame;

        setBorder(BorderFactory.createEmptyBorder(10, 15, 10, 15));

        welcome.setFont(welcome.getFont().deriveFont(Font.BOLD, 18f));

        JButton logout = new JButton("Logout");

        logout.addActionListener(e -> {
            user = null;
            frame.showLogin();
        });

        JPanel top = new JPanel(new BorderLayout());
        top.add(welcome, BorderLayout.WEST);
        top.add(logout, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);

        tabs.addTab("Account details", details);
        tabs.addTab("Add money", addMoney);
        tabs.addTab("Saved contacts", contacts);
        tabs.addTab("Change PIN", changePin);

        tabs.addChangeListener(e -> refresh());

        add(tabs, BorderLayout.CENTER);
    }

    void setUser(User user) {
        this.user = user;
        tabs.setSelectedIndex(0);
        refresh();
    }

    private void refresh() {
        if (user == null) {
            return;
        }

        welcome.setText("Welcome, " + user.getName());

        details.refresh();
        addMoney.refresh();
        contacts.refresh();
    }

    // ---------------- Tab 1: Account Details ----------------

    private class DetailsTab extends JPanel {

        private final JLabel upi = new JLabel();
        private final JLabel type = new JLabel();
        private final JLabel balance = new JLabel();
        private final JLabel spent = new JLabel();
        private final JLabel locked = new JLabel();

        private final JTextField newName = new JTextField(16);

        DetailsTab() {
            super(new BorderLayout(8, 8));

            setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

            JPanel form = new JPanel(new GridBagLayout());

            GuiUtil.addRow(form, 0, "UPI ID:", upi);
            GuiUtil.addRow(form, 1, "Account type:", type);
            GuiUtil.addRow(form, 2, "Balance:", balance);
            GuiUtil.addRow(form, 3, "Spent today:", spent);
            GuiUtil.addRow(form, 4, "Locked:", locked);
            GuiUtil.addRow(form, 5, "Change name:", newName);

            add(form, BorderLayout.CENTER);

            JButton rename = new JButton("Save new name");

            rename.addActionListener(e -> rename());

            add(GuiUtil.buttonRow(rename), BorderLayout.SOUTH);
        }

        void refresh() {
            upi.setText(user.getMaskedUpi());
            type.setText(user.getUserType());

            balance.setText(String.format("%.2f", user.getBalance()));

            spent.setText(String.format("%.2f of %.2f",
                    user.getDailySpent(), user.getDailyLimit()));

            locked.setText(String.valueOf(user.isLocked()));
        }

        private void rename() {
            try {
                frame.getService().updateName(
                        user.getUpiId(), newName.getText());

                newName.setText("");

                AccountPanel.this.refresh();

                GuiUtil.info(this, "Name updated.");

            } catch (InvalidUPIException | IllegalArgumentException e) {
                GuiUtil.error(this, e.getMessage());

            } catch (IllegalStateException e) {
                GuiUtil.error(this,
                        "Database problem: " + e.getMessage());
            }
        }
    }

    // ---------------- Tab 2: Add Money ----------------

    private class AddMoneyTab extends JPanel {

        private final JLabel balance = new JLabel();
        private final JTextField amount = new JTextField(12);

        AddMoneyTab() {
            super(new BorderLayout(8, 8));

            setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

            JPanel form = new JPanel(new GridBagLayout());

            GuiUtil.addRow(form, 0, "Current balance:", balance);
            GuiUtil.addRow(form, 1, "Amount to add:", amount);

            add(form, BorderLayout.CENTER);

            JButton add = new JButton("Add money");

            add.addActionListener(e -> addMoney());
            amount.addActionListener(e -> addMoney());

            add(GuiUtil.buttonRow(add), BorderLayout.SOUTH);
        }

        void refresh() {
            balance.setText(String.format("%.2f", user.getBalance()));
        }

        private void addMoney() {
            try {
                double value = ValidationUtil.parseAmount(amount.getText());

                frame.getService().addMoney(user, value);

                amount.setText("");

                AccountPanel.this.refresh();

                GuiUtil.info(this, String.format("Added %.2f", value));

            } catch (IllegalArgumentException e) {
                GuiUtil.error(this, "Invalid amount: " + e.getMessage());

            } catch (IllegalStateException e) {
                GuiUtil.error(this,
                        "Database problem: " + e.getMessage());
            }
        }
    }

    // ---------------- Tab 3: Saved Contacts ----------------

    private class ContactsTab extends JPanel {

        private final DefaultListModel<String> model = new DefaultListModel<>();
        private final JTextField contact = new JTextField(16);

        ContactsTab() {
            super(new BorderLayout(8, 8));

            setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

            add(new JScrollPane(new JList<>(model)), BorderLayout.CENTER);

            JPanel south = new JPanel(new BorderLayout(6, 6));

            south.add(new JLabel("Contact's UPI ID:"), BorderLayout.WEST);
            south.add(contact, BorderLayout.CENTER);

            JButton add = new JButton("Add contact");

            add.addActionListener(e -> addContact());

            south.add(add, BorderLayout.EAST);

            add(south, BorderLayout.SOUTH);
        }

        void refresh() {
            model.clear();
            user.getContacts().forEach(model::addElement);
        }

        private void addContact() {
            if (frame.getService().addContact(
                    user.getUpiId(), contact.getText().trim())) {

                contact.setText("");
                refresh();

            } else {
                GuiUtil.error(this,
                        "Could not add: that UPI ID is not registered (or it is your own).");
            }
        }
    }

    // ---------------- Tab 4: Change PIN ----------------

    private class ChangePinTab extends JPanel {

        private final JPasswordField oldPin = new JPasswordField(12);
        private final JPasswordField newPin = new JPasswordField(12);
        private final JPasswordField confirmPin = new JPasswordField(12);

        ChangePinTab() {
            super(new BorderLayout(8, 8));

            setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

            JPanel form = new JPanel(new GridBagLayout());

            GuiUtil.addRow(form, 0, "Current PIN:", oldPin);
            GuiUtil.addRow(form, 1, "New PIN:", newPin);
            GuiUtil.addRow(form, 2, "Repeat new PIN:", confirmPin);

            add(form, BorderLayout.CENTER);

            JButton save = new JButton("Change PIN");

            save.addActionListener(e -> changePin());

            confirmPin.addActionListener(e -> changePin());

            add(GuiUtil.buttonRow(save), BorderLayout.SOUTH);
        }

        private void changePin() {
            try {
                frame.getService().changePin(
                        user.getUpiId(),
                        new String(oldPin.getPassword()),
                        new String(newPin.getPassword()),
                        new String(confirmPin.getPassword())
                );

                clearFields();

                GuiUtil.info(this, "PIN changed successfully.");

            } catch (InvalidUPIException | InvalidPinException e) {

                clearFields();

                GuiUtil.error(this, e.getMessage());

            } catch (AccountLockedException e) {

                clearFields();

                GuiUtil.error(this, "LOCKED: " + e.getMessage());

                user = null;

                frame.showLogin();

            } catch (IllegalStateException e) {

                GuiUtil.error(this,
                        "Database problem: " + e.getMessage());
            }
        }

        private void clearFields() {
            oldPin.setText("");
            newPin.setText("");
            confirmPin.setText("");
        }
    }
}