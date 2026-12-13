package paypulse.gui;

import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Person B: a DocumentListener that runs one action for any change, so a text box can be used as a live filter. */
final class SimpleDocumentListener implements DocumentListener {

    private final Runnable action;

    SimpleDocumentListener(Runnable action) {
        this.action = action;
    }

    @Override public void insertUpdate(DocumentEvent e) { action.run(); }

    @Override public void removeUpdate(DocumentEvent e) { action.run(); }

    @Override public void changedUpdate(DocumentEvent e) { action.run(); }
}
