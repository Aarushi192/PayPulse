package paypulse.gui;

import paypulse.service.UserService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Font;
import java.io.File;
import java.io.IOException;

/** CSV import screen: choose a file, import it, and read the summary (accepted and rejected rows). */
class ImportDialog extends JDialog {

    private final UserService service;
    private final JTextField pathField = new JTextField("users.csv", 28);
    private final JTextArea result = new JTextArea(12, 50);

    ImportDialog(JFrame owner, UserService service) {
        super(owner, "Import users from CSV", true);
        this.service = service;

        JPanel top = new JPanel(new BorderLayout(6, 6));
        top.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));
        JButton browse = new JButton("Browse...");
        JButton doImport = new JButton("Import");
        browse.addActionListener(e -> browse());
        doImport.addActionListener(e -> runImport());
        JPanel buttons = new JPanel();
        buttons.add(browse);
        buttons.add(doImport);
        top.add(pathField, BorderLayout.CENTER);
        top.add(buttons, BorderLayout.EAST);

        result.setEditable(false);
        result.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JPanel center = new JPanel(new BorderLayout());
        center.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        center.add(new JScrollPane(result), BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        pack();
        setLocationRelativeTo(owner);
    }

    private void browse() {
        JFileChooser chooser = new JFileChooser(new File("."));
        chooser.setFileFilter(new FileNameExtensionFilter("CSV files", "csv"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            pathField.setText(chooser.getSelectedFile().getPath());
        }
    }

    private void runImport() {
        try {
            result.setText(service.importFromFile(pathField.getText().trim()).getSummary());
        } catch (IOException e) {
            GuiUtil.error(this, "Could not read the file: " + e.getMessage());
        } catch (IllegalStateException e) {
            GuiUtil.error(this, "Database problem: " + e.getMessage());
        }
    }
}