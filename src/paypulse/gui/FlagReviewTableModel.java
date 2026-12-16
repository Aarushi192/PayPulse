package paypulse.gui;

import paypulse.model.FraudFlag;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

/** Table model for the review screen: one row per fraud flag, with the review decision and note. */
public class FlagReviewTableModel extends AbstractTableModel {
    private static final String[] COLUMNS = {"Flag ID", "Txn", "Sender", "Reason", "Risk", "Review", "Note"};
    private List<FraudFlag> flags = new ArrayList<>();

    public void setFlags(List<FraudFlag> newFlags) {
        this.flags = new ArrayList<>(newFlags);
        fireTableDataChanged();
    }

    public FraudFlag getFlagAt(int row) {
        return flags.get(row);
    }

    @Override public int getRowCount() { return flags.size(); }
    @Override public int getColumnCount() { return COLUMNS.length; }
    @Override public String getColumnName(int c) { return COLUMNS[c]; }

    @Override
    public Object getValueAt(int row, int col) {
        FraudFlag f = flags.get(row);
        switch (col) {
            case 0: return f.getId();
            case 1: return f.getTransactionId();
            case 2: return f.getSenderUpi();
            case 3: return f.getReason();
            case 4: return FraudFlag.riskLabel(f.getRiskScore());
            case 5: return f.getReviewStatus().getLabel();
            default: return f.getReviewNote();
        }
    }
}
