package paypulse.gui;

import paypulse.model.FraudFlag;
import paypulse.model.P2PTransaction;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;

import java.util.List;
import java.util.concurrent.ExecutionException;

// Fraud dashboard: flags JTable + risk colours + DB operations (SwingWorker mein)
public class FraudDashboardPanel extends JPanel {
    private final AdminContext ctx;
    private final FraudFlagTableModel model = new FraudFlagTableModel();
    private final JTable table = new JTable(model);
    private final JLabel summary = new JLabel("No data yet");
    private final JButton sampleBtn = new JButton("Run sample check");
    private final JButton loadBtn = new JButton("Load from DB");
    private final JButton saveBtn = new JButton("Save to DB");
    private int nextTxnId = 1;

    public FraudDashboardPanel(AdminContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel title = new JLabel("Fraud Dashboard");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        JPanel top = new JPanel(new BorderLayout());
        top.add(title, BorderLayout.WEST);
        top.add(summary, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        table.setRowHeight(24);
        table.getColumnModel().getColumn(3).setCellRenderer(new RiskRenderer());   // risk colour
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(sampleBtn); buttons.add(loadBtn); buttons.add(saveBtn);
        add(buttons, BorderLayout.SOUTH);

        sampleBtn.addActionListener(e -> runSample());
        loadBtn.addActionListener(e -> loadFromDb());
        saveBtn.addActionListener(e -> saveToDb());
    }

    // Risk column: HIGH laal, MEDIUM orange, LOW hara
    private static class RiskRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int r, int c) {
            Component comp = super.getTableCellRendererComponent(t, v, sel, focus, r, c);
            if (!sel) {
                String s = String.valueOf(v);
                comp.setForeground(s.equals("HIGH") ? new Color(180, 0, 0)
                        : s.equals("MEDIUM") ? new Color(200, 110, 0) : new Color(0, 130, 0));
            }
            setHorizontalAlignment(CENTER);
            return comp;
        }
    }

    private void showFlags(List<FraudFlag> flags) {
        model.setFlags(flags);
        long high = flags.stream().filter(f -> f.getRiskScore() == FraudFlag.HIGH).count();
        long med = flags.stream().filter(f -> f.getRiskScore() == FraudFlag.MEDIUM).count();
        long low = flags.size() - high - med;
        summary.setText("Total " + flags.size() + "  |  HIGH " + high + "  MEDIUM " + med + "  LOW " + low);
    }

    private void setBusy(boolean busy) {
        sampleBtn.setEnabled(!busy); loadBtn.setEnabled(!busy); saveBtn.setEnabled(!busy);
        setCursor(busy ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
    }

    private void error(String msg, Throwable t) {
        Throwable root = (t instanceof ExecutionException && t.getCause() != null) ? t.getCause() : t;
        JOptionPane.showMessageDialog(this, msg + "\n" + root.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
    }

    // Sample transactions FraudService se guzarte hain (lambda rules chalte hain)
    private void runSample() {
        Object[][] data = {
                {"aarushi@upi", 15000.0, 0}, {"rahul@upi", 500.0, 0},
                {"neha@upi", 200.0, 0}, {"neha@upi", 250.0, 10}, {"neha@upi", 300.0, 20},
                {"rahul@upi", 6000.0, 90}};
        for (Object[] d : data) {
            ctx.service.check(new P2PTransaction((String) d[0], "shop@upi",
                    (Double) d[1]));
        }
        List<FraudFlag> flags = ctx.service.flagsByPriority();
        showFlags(flags);
        long high = flags.stream().filter(f -> f.getRiskScore() == FraudFlag.HIGH).count();
        if (high > 0) {
            JOptionPane.showMessageDialog(this, high + " HIGH risk flag(s) detected!",
                    "Fraud alert", JOptionPane.WARNING_MESSAGE);
        }
    }

    // DB se padhna: SwingWorker => GUI freeze nahi hoti
    private void loadFromDb() {
        setBusy(true);
        new SwingWorker<List<FraudFlag>, Void>() {
            @Override protected List<FraudFlag> doInBackground() throws Exception { return ctx.repo.findAll(); }
            @Override protected void done() {
                try { showFlags(get()); }
                catch (Exception e) { error("Could not load flags from database.", e); }
                finally { setBusy(false); }
            }
        }.execute();
    }

    private void saveToDb() {
        List<FraudFlag> flags = ctx.service.flagsByPriority();
        if (flags.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Save karne ke liye koi flag nahi. Pehle 'Run sample check' chalao.",
                    "Nothing to save", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        setBusy(true);
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception { ctx.repo.saveAll(flags); return null; }
            @Override protected void done() {
                try {
                    get();
                    JOptionPane.showMessageDialog(FraudDashboardPanel.this, flags.size() + " flag(s) saved to database.");
                } catch (Exception e) { error("Could not save flags to database.", e); }
                finally { setBusy(false); }
            }
        }.execute();
    }
}
