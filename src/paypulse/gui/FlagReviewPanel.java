package paypulse.gui;

import paypulse.model.FraudFlag;
import paypulse.model.ReviewStatus;
import paypulse.model.User;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

/** Admin screen: review a fraud flag as "confirmed fraud" or "false alarm", with a note. */
public class FlagReviewPanel extends JPanel {
    private static final String ALL = "All flags";

    private final AdminContext ctx;
    private final FlagReviewTableModel model = new FlagReviewTableModel();
    private final JTable table = new JTable(model);
    private final JComboBox<Object> filterBox = new JComboBox<>();
    private final JLabel status = new JLabel(" ");
    private final JButton refreshBtn = new JButton("Refresh");
    private final JButton reviewBtn = new JButton("Review selected...");
    private List<FraudFlag> allFlags = new ArrayList<>();

    public FlagReviewPanel(AdminContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel title = new JLabel("Review Fraud Flags");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        filterBox.addItem(ALL);
        for (ReviewStatus s : ReviewStatus.values()) {
            filterBox.addItem(s);
        }
        JPanel top = new JPanel(new BorderLayout());
        top.add(title, BorderLayout.WEST);
        JPanel filterRow = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        filterRow.add(new JLabel("Show:"));
        filterRow.add(filterBox);
        top.add(filterRow, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        table.setRowHeight(24);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(refreshBtn);
        buttons.add(reviewBtn);
        bottom.add(buttons, BorderLayout.WEST);
        bottom.add(status, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        filterBox.addActionListener(e -> applyFilter());
        refreshBtn.addActionListener(e -> refresh());
        reviewBtn.addActionListener(e -> reviewSelected());
    }

    /** Loads the flags from MySQL (SwingWorker, so the window does not freeze). */
    public void refresh() {
        setBusy(true);
        new SwingWorker<List<FraudFlag>, Void>() {
            @Override protected List<FraudFlag> doInBackground() throws Exception { return ctx.repo.findAll(); }
            @Override protected void done() {
                try {
                    allFlags = get();
                    applyFilter();
                } catch (Exception e) {
                    GuiMessages.error(FlagReviewPanel.this, "Could not load flags", e);
                } finally {
                    setBusy(false);
                }
            }
        }.execute();
    }

    private void applyFilter() {
        Object chosen = filterBox.getSelectedItem();
        List<FraudFlag> shown = new ArrayList<>();
        for (FraudFlag f : allFlags) {
            if (!(chosen instanceof ReviewStatus) || f.getReviewStatus() == chosen) {
                shown.add(f);
            }
        }
        model.setFlags(shown);
        long pending = allFlags.stream().filter(f -> f.getReviewStatus() == ReviewStatus.PENDING).count();
        status.setText("  " + shown.size() + " shown, " + pending + " waiting for review");
    }

    private void setBusy(boolean busy) {
        refreshBtn.setEnabled(!busy);
        reviewBtn.setEnabled(!busy);
        setCursor(busy ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
    }

    private void reviewSelected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            GuiMessages.info(this, "Nothing selected", "Select a flag in the table first.");
            return;
        }
        FraudFlag flag = model.getFlagAt(row);

        JComboBox<ReviewStatus> decision = new JComboBox<>(
                new ReviewStatus[]{ReviewStatus.CONFIRMED_FRAUD, ReviewStatus.FALSE_ALARM});
        JTextField note = new JTextField(28);
        JPanel form = new JPanel(new GridLayout(0, 1, 4, 4));
        form.add(new JLabel(flag + ""));
        form.add(new JLabel("Decision:"));
        form.add(decision);
        form.add(new JLabel("Note (required):"));
        form.add(note);
        int ok = JOptionPane.showConfirmDialog(this, form, "Review flag #" + flag.getId(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) {
            return;
        }
        ReviewStatus chosen = (ReviewStatus) decision.getSelectedItem();
        saveReview(flag, chosen, note.getText());
    }

    private void saveReview(FraudFlag flag, ReviewStatus decision, String note) {
        setBusy(true);
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                ctx.reviews.review(flag.getId(), decision, note);
                return null;
            }
            @Override protected void done() {
                try {
                    get();
                    setBusy(false);
                    refresh();
                    if (decision == ReviewStatus.CONFIRMED_FRAUD) {
                        offerFreeze(flag);
                    }
                } catch (ExecutionException e) {
                    setBusy(false);
                    if (e.getCause() instanceof IllegalArgumentException) {      // wrong input, not a crash
                        GuiMessages.warning(FlagReviewPanel.this, "Review not saved", e.getCause().getMessage());
                    } else {
                        GuiMessages.error(FlagReviewPanel.this, "Could not save the review", e);
                    }
                } catch (InterruptedException e) {
                    setBusy(false);
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    /** After "confirmed fraud" the admin can freeze the sender straight away. */
    private void offerFreeze(FraudFlag flag) {
        if (ctx.users == null || flag.getSenderUpi() == null) {
            return;
        }
        User sender = ctx.users.getUser(flag.getSenderUpi());
        if (sender == null || sender.isFrozen()) {
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this,
                "Fraud confirmed. Freeze account " + flag.getSenderUpi() + " now?",
                "Freeze account?", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        String reason = "Confirmed fraud (flag #" + flag.getId() + ")";
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                ctx.users.freezeAccount(flag.getSenderUpi(), reason);
                return null;
            }
            @Override protected void done() {
                try {
                    get();
                    GuiMessages.info(FlagReviewPanel.this, "Account frozen", flag.getSenderUpi() + " is now frozen.");
                } catch (Exception e) {
                    GuiMessages.error(FlagReviewPanel.this, "Could not freeze the account", e);
                }
            }
        }.execute();
    }
}
