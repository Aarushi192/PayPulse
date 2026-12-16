package paypulse.gui;

import paypulse.model.User;
import paypulse.repository.FraudFlagRepository;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Admin screen: freeze or unfreeze an account. A frozen account cannot send payments. */
public class AccountFreezePanel extends JPanel {
    private final AdminContext ctx;
    private final AccountTableModel model = new AccountTableModel();
    private final JTable table = new JTable(model);
    private final JLabel status = new JLabel(" ");
    private final JButton refreshBtn = new JButton("Refresh");
    private final JButton freezeBtn = new JButton("Freeze selected...");
    private final JButton unfreezeBtn = new JButton("Unfreeze selected");

    public AccountFreezePanel(AdminContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel title = new JLabel("Freeze / Unfreeze Accounts");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        add(title, BorderLayout.NORTH);

        table.setRowHeight(24);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(3).setCellRenderer(new StatusRenderer());
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(refreshBtn);
        buttons.add(freezeBtn);
        buttons.add(unfreezeBtn);
        bottom.add(buttons, BorderLayout.WEST);
        bottom.add(status, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        refreshBtn.addActionListener(e -> refresh());
        freezeBtn.addActionListener(e -> freezeSelected());
        unfreezeBtn.addActionListener(e -> unfreezeSelected());

        if (ctx.users == null) {                       // opened without the shared account service
            refreshBtn.setEnabled(false);
            freezeBtn.setEnabled(false);
            unfreezeBtn.setEnabled(false);
            status.setText("  Not connected to the accounts. Open Admin from the PayPulse start page.");
        }
    }

    // FROZEN laal, LOCKED orange
    private static class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int r, int c) {
            Component comp = super.getTableCellRendererComponent(t, v, sel, focus, r, c);
            if (!sel) {
                String s = String.valueOf(v);
                comp.setForeground(s.equals("FROZEN") ? new Color(180, 0, 0)
                        : s.startsWith("LOCKED") ? new Color(200, 110, 0) : new Color(0, 130, 0));
            }
            return comp;
        }
    }

    /** Accounts come from memory; flag counts come from MySQL in a SwingWorker (null = database not available). */
    public void refresh() {
        if (ctx.users == null) {
            return;
        }
        new SwingWorker<Map<String, Integer>, Void>() {
            @Override protected Map<String, Integer> doInBackground() {
                try {
                    return new FraudFlagRepository().flagCountPerSender();
                } catch (SQLException e) {
                    return null;
                }
            }
            @Override protected void done() {
                try {
                    Map<String, Integer> counts = get();
                    List<User> all = ctx.users.getAllUsers();
                    all.sort(Comparator.comparing(User::getName, String.CASE_INSENSITIVE_ORDER));
                    model.setData(all, counts);
                    long frozen = all.stream().filter(User::isFrozen).count();
                    status.setText("  " + all.size() + " accounts, " + frozen + " frozen"
                            + (counts == null ? "  (flag counts need the database)" : ""));
                } catch (Exception e) {
                    GuiMessages.error(AccountFreezePanel.this, "Could not load accounts", e);
                }
            }
        }.execute();
    }

    private User selectedUser() {
        int row = table.getSelectedRow();
        if (row < 0) {
            GuiMessages.info(this, "Nothing selected", "Select an account in the table first.");
            return null;
        }
        return model.getUserAt(row);
    }

    private void freezeSelected() {
        User user = selectedUser();
        if (user == null) {
            return;
        }
        if (user.isFrozen()) {
            GuiMessages.info(this, "Already frozen", user.getUpiId() + " is already frozen.");
            return;
        }
        String reason = JOptionPane.showInputDialog(this,
                "Why are you freezing " + user.getUpiId() + "?", "Freeze account", JOptionPane.QUESTION_MESSAGE);
        if (reason == null) {                                  // Cancel
            return;
        }
        runChange(() -> ctx.users.freezeAccount(user.getUpiId(), reason), user.getUpiId() + " is now frozen.");
    }

    private void unfreezeSelected() {
        User user = selectedUser();
        if (user == null) {
            return;
        }
        if (!user.isFrozen()) {
            GuiMessages.info(this, "Not frozen", user.getUpiId() + " is not frozen.");
            return;
        }
        int ok = JOptionPane.showConfirmDialog(this, "Unfreeze " + user.getUpiId() + "?",
                "Unfreeze account", JOptionPane.YES_NO_OPTION);
        if (ok == JOptionPane.YES_OPTION) {
            runChange(() -> ctx.users.unfreezeAccount(user.getUpiId()), user.getUpiId() + " is active again.");
        }
    }

    private interface AccountChange {
        void run() throws Exception;
    }

    /** The database update runs in a SwingWorker; errors are shown in a dialog and the table is reloaded. */
    private void runChange(AccountChange change, String successMessage) {
        freezeBtn.setEnabled(false);
        unfreezeBtn.setEnabled(false);
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                change.run();
                return null;
            }
            @Override protected void done() {
                try {
                    get();
                    GuiMessages.info(AccountFreezePanel.this, "Done", successMessage);
                } catch (Exception e) {
                    GuiMessages.error(AccountFreezePanel.this, "Could not change the account", e);
                } finally {
                    freezeBtn.setEnabled(true);
                    unfreezeBtn.setEnabled(true);
                    refresh();
                }
            }
        }.execute();
    }
}
