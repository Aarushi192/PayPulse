package paypulse.gui;

import paypulse.service.AccountReports;
import paypulse.service.UserService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Font;

/** Account reports screen: sorted users, richest users, locked accounts, total money. */
class ReportsDialog extends JDialog {

    private final UserService service;
    private final JTextArea text = new JTextArea(16, 55);

    ReportsDialog(JFrame owner, UserService service) {
        super(owner, "Account reports", true);
        this.service = service;

        text.setEditable(false);
        text.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        text.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> load());

        add(new JScrollPane(text), BorderLayout.CENTER);
        add(refresh, BorderLayout.SOUTH);
        load();
        pack();
        setLocationRelativeTo(owner);
    }

    private void load() {
        text.setText(AccountReports.build(service));
        text.setCaretPosition(0);
    }
}