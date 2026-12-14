package paypulse.gui;

import paypulse.model.Transaction;
import paypulse.service.BackupService;
import paypulse.service.StatementExporter;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Person B: payment history in a JTable. Click a column heading to sort; the boxes above filter the rows.
 * Double-click a row to open its receipt. The shown rows can be exported with a JFileChooser.
 */
public class HistoryPanel extends JPanel {

    private final PaymentContext ctx;
    private final Consumer<Integer> openReceipt;
    private final PaymentTableModel model = new PaymentTableModel();
    private final JTable table = new JTable(model);
    private final TableRowSorter<PaymentTableModel> sorter = new TableRowSorter<>(model);

    private final JComboBox<String> statusBox = new JComboBox<>(new String[]{"All", "SUCCESS", "FAILED", "PENDING"});
    private final JComboBox<String> typeBox = new JComboBox<>(new String[]{"All", "P2P", "BILL", "SAVE", "UNSAVE"});
    private final JComboBox<String> directionBox = new JComboBox<>(new String[]{"All", "Sent", "Received"});
    private final JTextField searchField = new JTextField(14);
    private final JLabel countLabel = new JLabel(" ");

    public HistoryPanel(PaymentContext ctx, Consumer<Integer> openReceipt) {
        this.ctx = ctx;
        this.openReceipt = openReceipt;
        setLayout(new BorderLayout(6, 6));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        filters.add(new JLabel("Status"));
        filters.add(statusBox);
        filters.add(new JLabel("Type"));
        filters.add(typeBox);
        filters.add(new JLabel("Direction"));
        filters.add(directionBox);
        filters.add(new JLabel("Search (UPI or note)"));
        filters.add(searchField);
        JButton clear = new JButton("Clear filters");
        filters.add(clear);
        add(filters, BorderLayout.NORTH);

        table.setRowSorter(sorter);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.getColumnModel().getColumn(4).setCellRenderer(new MoneyRenderer());
        table.getColumnModel().getColumn(5).setCellRenderer(new MoneyRenderer());
        table.getColumnModel().getColumn(PaymentTableModel.COL_STATUS).setCellRenderer(new StatusRenderer());
        table.getColumnModel().getColumn(0).setPreferredWidth(40);
        table.getColumnModel().getColumn(1).setPreferredWidth(50);
        table.getColumnModel().getColumn(7).setPreferredWidth(140);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(countLabel, BorderLayout.WEST);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        JButton receipt = new JButton("View receipt");
        JButton export = new JButton("Export shown rows...");
        JButton removeFailed = new JButton("Remove failed");
        buttons.add(receipt);
        buttons.add(export);
        buttons.add(removeFailed);
        bottom.add(buttons, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);

        // Any change in a filter box rebuilds the combined filter
        statusBox.addActionListener(e -> applyFilters());
        typeBox.addActionListener(e -> applyFilters());
        directionBox.addActionListener(e -> applyFilters());
        searchField.getDocument().addDocumentListener(new SimpleDocumentListener(this::applyFilters));
        clear.addActionListener(e -> {
            statusBox.setSelectedIndex(0);
            typeBox.setSelectedIndex(0);
            directionBox.setSelectedIndex(0);
            searchField.setText("");
        });
        receipt.addActionListener(e -> openSelectedReceipt());
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    openSelectedReceipt();
                }
            }
        });
        export.addActionListener(e -> export());
        removeFailed.addActionListener(e -> {
            int removed = ctx.history.removeFailed();
            ctx.fireChanged();
            GuiMessages.info(this, "Remove failed", "Removed " + removed + " failed payment(s) from the history.");
        });

        ctx.addListener(this::refresh);
        refresh();
    }

    private void refresh() {
        model.setPayments(ctx.history.getAll());
        updateCount();
    }

    private void updateCount() {
        countLabel.setText("Showing " + table.getRowCount() + " of " + model.getRowCount() + " payment(s)");
    }

    // ---------------- Filtering ----------------
    private void applyFilters() {
        List<RowFilter<PaymentTableModel, Integer>> filters = new ArrayList<>();
        addExact(filters, statusBox, PaymentTableModel.COL_STATUS);
        addExact(filters, typeBox, PaymentTableModel.COL_TYPE);
        String me = ctx.sender.getUpiId();
        switch ((String) directionBox.getSelectedItem()) {
            case "Sent" -> filters.add(RowFilter.regexFilter("^" + Pattern.quote(me) + "$", PaymentTableModel.COL_FROM));
            case "Received" -> filters.add(RowFilter.regexFilter("^" + Pattern.quote(me) + "$", PaymentTableModel.COL_TO));
            default -> { }
        }
        String text = searchField.getText().trim();
        if (!text.isEmpty()) {
            filters.add(RowFilter.regexFilter("(?i)" + Pattern.quote(text),
                    PaymentTableModel.COL_FROM, PaymentTableModel.COL_TO, PaymentTableModel.COL_NOTE));
        }
        sorter.setRowFilter(filters.isEmpty() ? null : RowFilter.andFilter(filters));   // all conditions must match
        updateCount();
    }

    private void addExact(List<RowFilter<PaymentTableModel, Integer>> filters, JComboBox<String> box, int column) {
        String value = (String) box.getSelectedItem();
        if (!"All".equals(value)) {
            filters.add(RowFilter.regexFilter("^" + Pattern.quote(value) + "$", column));
        }
    }

    // ---------------- Receipt ----------------
    private void openSelectedReceipt() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            GuiMessages.info(this, "View receipt", "Select a payment first.");
            return;
        }
        Transaction t = model.getPayment(table.convertRowIndexToModel(viewRow));   // the view row may be sorted or filtered
        openReceipt.accept(t.getId());
    }

    // ---------------- Export ----------------
    private List<Transaction> shownPayments() {
        List<Transaction> shown = new ArrayList<>();
        for (int viewRow = 0; viewRow < table.getRowCount(); viewRow++) {
            shown.add(model.getPayment(table.convertRowIndexToModel(viewRow)));
        }
        return shown;
    }

    private void export() {
        List<Transaction> shown = shownPayments();
        if (shown.isEmpty()) {
            GuiMessages.info(this, "Export statement", "There are no payments to export.");
            return;
        }
        String handle = ctx.sender.getUpiId().substring(0, ctx.sender.getUpiId().indexOf('@'));
        JFileChooser chooser = new JFileChooser(new File("statements").isDirectory() ? new File("statements") : new File("."));
        chooser.setDialogTitle("Export " + shown.size() + " shown payment(s)");
        FileNameExtensionFilter csvFilter = new FileNameExtensionFilter("CSV file (*.csv)", "csv");
        FileNameExtensionFilter txtFilter = new FileNameExtensionFilter("Text statement (*.txt)", "txt");
        chooser.addChoosableFileFilter(txtFilter);
        chooser.setFileFilter(csvFilter);
        chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), handle + "_statement.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        boolean asText = file.getName().toLowerCase().endsWith(".txt")
                || (chooser.getFileFilter() == txtFilter && !file.getName().toLowerCase().endsWith(".csv"));
        if (!file.getName().contains(".")) {
            file = new File(file.getPath() + (asText ? ".txt" : ".csv"));
        }
        if (file.exists() && JOptionPane.showConfirmDialog(this, file.getName() + " already exists. Replace it?",
                "Export statement", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        writeStatement(shown, file, asText);
    }

    /** The file writing runs in a SwingWorker so the window stays responsive. */
    private void writeStatement(List<Transaction> shown, File file, boolean asText) {
        ctx.setBusy(true, "Exporting statement...");
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                StatementExporter exporter = new StatementExporter();
                if (asText) {
                    exporter.exportText(shown, file);
                    return "Saved " + shown.size() + " payment(s) to " + file.getPath();
                }
                int rows = exporter.exportCsv(shown, file);
                File copy = new BackupService(new File("backups")).backup(file);
                return "Saved " + rows + " payment(s) to " + file.getPath() + "\nBackup copy: " + copy.getPath();
            }

            @Override
            protected void done() {
                try {
                    String message = get();
                    ctx.setBusy(false, "Statement exported");
                    GuiMessages.info(HistoryPanel.this, "Export statement", message);
                } catch (Exception e) {
                    ctx.setBusy(false, "Export failed");
                    GuiMessages.error(HistoryPanel.this, "Could not write the statement", e);
                }
            }
        }.execute();
    }

    // ---------------- Cell renderers ----------------
    /** Shows money with two decimals, right-aligned. */
    private static class MoneyRenderer extends DefaultTableCellRenderer {
        MoneyRenderer() {
            setHorizontalAlignment(RIGHT);
        }

        @Override
        protected void setValue(Object value) {
            setText(value instanceof Double d ? String.format("%.2f", d) : "");
        }
    }

    /** Green for SUCCESS, red for FAILED. */
    private static class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                       boolean focus, int row, int col) {
            Component c = super.getTableCellRendererComponent(t, value, selected, focus, row, col);
            if (!selected) {
                c.setForeground("SUCCESS".equals(value) ? new Color(0, 120, 0)
                        : "FAILED".equals(value) ? new Color(180, 0, 0) : t.getForeground());
            }
            return c;
        }
    }
}
