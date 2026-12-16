package paypulse.gui;

import paypulse.model.User;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Table model for the freeze screen: one row per account, with its status and number of fraud flags. */
public class AccountTableModel extends AbstractTableModel {
    private static final String[] COLUMNS = {"UPI ID", "Name", "Type", "Status", "Flags", "Freeze reason"};
    private List<User> users = new ArrayList<>();
    private Map<String, Integer> flagCounts = Map.of();      // empty if the database is not available

    public void setData(List<User> newUsers, Map<String, Integer> counts) {
        this.users = new ArrayList<>(newUsers);
        this.flagCounts = counts == null ? Map.of() : counts;
        fireTableDataChanged();
    }

    public User getUserAt(int row) {
        return users.get(row);
    }

    @Override public int getRowCount() { return users.size(); }
    @Override public int getColumnCount() { return COLUMNS.length; }
    @Override public String getColumnName(int c) { return COLUMNS[c]; }

    @Override
    public Object getValueAt(int row, int col) {
        User u = users.get(row);
        switch (col) {
            case 0: return u.getUpiId();
            case 1: return u.getName();
            case 2: return u.getUserType();
            case 3: return u.isFrozen() ? "FROZEN" : (u.isLocked() ? "LOCKED (PIN)" : "ACTIVE");
            case 4: return flagCounts.getOrDefault(u.getUpiId(), 0);
            default: return u.getFrozenReason();
        }
    }
}
