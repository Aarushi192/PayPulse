package paypulse.gui;

import paypulse.model.Transaction;

import javax.swing.table.AbstractTableModel;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Person B: feeds the payment history JTable. It only holds the data; sorting and filtering are done by the table's sorter. */
public class PaymentTableModel extends AbstractTableModel {

    public static final int COL_FROM = 2;
    public static final int COL_TO = 3;
    public static final int COL_STATUS = 6;
    public static final int COL_TYPE = 1;
    public static final int COL_NOTE = 8;

    private static final String[] COLUMNS = {"ID", "Type", "From", "To", "Amount", "Fee", "Status", "Time", "Note"};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private List<Transaction> payments = new ArrayList<>();

    public void setPayments(List<Transaction> list) {
        this.payments = new ArrayList<>(list);
        fireTableDataChanged();
    }

    public Transaction getPayment(int modelRow) {
        return payments.get(modelRow);
    }

    @Override public int getRowCount() { return payments.size(); }

    @Override public int getColumnCount() { return COLUMNS.length; }

    @Override public String getColumnName(int column) { return COLUMNS[column]; }

    /** The column class tells the sorter to sort numbers as numbers, not as text. */
    @Override
    public Class<?> getColumnClass(int column) {
        return switch (column) {
            case 0 -> Integer.class;
            case 4, 5 -> Double.class;
            default -> String.class;
        };
    }

    @Override
    public Object getValueAt(int row, int column) {
        Transaction t = payments.get(row);
        return switch (column) {
            case 0 -> t.getId();
            case 1 -> t.getTxnType();
            case 2 -> t.getSenderUpi();
            case 3 -> t.getReceiverUpi();
            case 4 -> t.getAmount();
            case 5 -> t.calculateFee();
            case 6 -> t.getStatus().name();
            case 7 -> t.getTimestamp().format(TIME);          // this pattern sorts correctly as text
            default -> t.getNote();
        };
    }
}
