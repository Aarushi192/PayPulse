package paypulse.gui;

import paypulse.exception.ReportExportException;
import paypulse.model.Report;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.util.function.Supplier;

// Ek hi class do screens ke liye: Top Senders report aur Flagged Accounts report.
// Supplier<Report> = "jab zaroorat ho tab taza report banao" (lambda se aata hai).
public class ReportPanel extends JPanel {
    private final Supplier<Report> reportSupplier;
    private final JTextArea area = new JTextArea();
    private final JButton generateBtn = new JButton("Generate");
    private final JButton exportBtn = new JButton("Export...");
    private Report current;

    public ReportPanel(String title, Supplier<Report> reportSupplier) {
        this.reportSupplier = reportSupplier;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel heading = new JLabel(title);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 18f));
        add(heading, BorderLayout.NORTH);

        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        add(new JScrollPane(area), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(generateBtn); buttons.add(exportBtn);
        add(buttons, BorderLayout.SOUTH);

        generateBtn.addActionListener(e -> generate());
        exportBtn.addActionListener(e -> export());
    }

    public void generate() {
        generateBtn.setEnabled(false);
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() {
                current = reportSupplier.get();
                return current.generate();
            }
            @Override protected void done() {
                try { area.setText(get()); }
                catch (Exception e) {
                    JOptionPane.showMessageDialog(ReportPanel.this, "Report generate nahi ho saki:\n" + e.getMessage(),
                            "Error", JOptionPane.ERROR_MESSAGE);
                } finally { generateBtn.setEnabled(true); }
            }
        }.execute();
    }

    private void export() {
        if (current == null) {
            JOptionPane.showMessageDialog(this, "Pehle 'Generate' dabao.", "No report", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("report.txt"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        String path = chooser.getSelectedFile().getPath();
        Report toExport = current;

        exportBtn.setEnabled(false);
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception { toExport.export(path); return null; }
            @Override protected void done() {
                try {
                    get();
                    JOptionPane.showMessageDialog(ReportPanel.this, "Report exported:\n" + path);
                } catch (Exception e) {
                    Throwable t = e.getCause() != null ? e.getCause() : e;
                    String detail = (t instanceof ReportExportException && t.getCause() != null)
                            ? t.getMessage() + " (" + t.getCause().getMessage() + ")" : t.getMessage();
                    JOptionPane.showMessageDialog(ReportPanel.this, "Export fail:\n" + detail,
                            "Export error", JOptionPane.ERROR_MESSAGE);
                } finally { exportBtn.setEnabled(true); }
            }
        }.execute();
    }
}
