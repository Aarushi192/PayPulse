package paypulse.gui;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.Insets;

/** Small helpers shared by every account screen. */
final class GuiUtil {

    private GuiUtil() { }

    /** Validation and other errors are shown to the user with JOptionPane. */
    static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "PayPulse - Error", JOptionPane.ERROR_MESSAGE);
    }

    static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "PayPulse", JOptionPane.INFORMATION_MESSAGE);
    }

    static JLabel heading(String text) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 22f));
        return label;
    }

    /** Adds one "label: field" row to a form that uses GridBagLayout. */
    static void addRow(JPanel form, int row, String label, JComponent field) {
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 8, 6, 8);
        c.gridy = row;

        c.gridx = 0;
        c.anchor = GridBagConstraints.EAST;
        form.add(new JLabel(label), c);

        c.gridx = 1;
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        form.add(field, c);
    }

    static JPanel buttonRow(JButton... buttons) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 5));
        for (JButton b : buttons) {
            panel.add(b);
        }
        return panel;
    }
}