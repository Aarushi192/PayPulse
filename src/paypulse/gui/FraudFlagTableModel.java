package paypulse.gui;

import paypulse.model.FraudFlag;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

// JTable ka data model: FraudFlag list -> rows
public class FraudFlagTableModel extends AbstractTableModel {
    private static final String[] COLUMNS = {"Flag ID", "Transaction", "Reason", "Risk"};
    private List<FraudFlag> flags = new ArrayList<>();

    public void setFlags(List<FraudFlag> newFlags) {
        this.flags = new ArrayList<>(newFlags);
        fireTableDataChanged();
    }

    public List<FraudFlag> getFlags() { return flags; }

    @Override public int getRowCount() { return flags.size(); }
    @Override public int getColumnCount() { return COLUMNS.length; }
    @Override public String getColumnName(int c) { return COLUMNS[c]; }

    @Override
    public Object getValueAt(int row, int col) {
        FraudFlag f = flags.get(row);
        switch (col) {
            case 0: return f.getId();
            case 1: return f.getTransactionId();
            case 2: return f.getReason();
            default: return FraudFlag.riskLabel(f.getRiskScore());
        }
    }
}
