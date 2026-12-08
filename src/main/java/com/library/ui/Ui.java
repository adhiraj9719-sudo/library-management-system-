package com.library.ui;

import com.library.exception.LibraryException;
import com.library.exception.ValidationException;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/** Small dialog helpers shared by all windows. */
public final class Ui {

    private Ui() {
    }

    public static void showError(Component parent, Exception e) {
        // LibraryException messages are written for users; anything else is a bug, so say so plainly.
        String message = e instanceof LibraryException ? e.getMessage() : "Unexpected problem: " + e;
        JOptionPane.showMessageDialog(parent, message, "Library", JOptionPane.ERROR_MESSAGE);
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Library", JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean confirm(Component parent, String message) {
        return JOptionPane.showConfirmDialog(parent, message, "Please confirm", JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    /**
     * Shows a labelled form and returns the entered values, or null if cancelled.
     *
     * @param passwordFields indexes of fields that must be masked
     */
    public static String[] form(Component parent, String title, String[] labels, String[] initial, int... passwordFields) {
        JPanel panel = new JPanel(new GridBagLayout());
        JTextField[] fields = new JTextField[labels.length];
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 4, 3, 4);
        for (int i = 0; i < labels.length; i++) {
            boolean masked = false;
            for (int p : passwordFields) {
                masked |= p == i;
            }
            fields[i] = masked ? new JPasswordField(24) : new JTextField(initial == null ? "" : initial[i], 24);
            c.gridx = 0;
            c.gridy = i;
            c.anchor = GridBagConstraints.LINE_END;
            c.weightx = 0;
            panel.add(new JLabel(labels[i] + ":"), c);
            c.gridx = 1;
            c.anchor = GridBagConstraints.LINE_START;
            c.fill = GridBagConstraints.HORIZONTAL;
            c.weightx = 1;
            panel.add(fields[i], c);
        }
        if (JOptionPane.showConfirmDialog(parent, panel, title, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return null;
        }
        String[] values = new String[labels.length];
        for (int i = 0; i < values.length; i++) {
            values[i] = fields[i] instanceof JPasswordField pf ? new String(pf.getPassword()) : fields[i].getText();
        }
        return values;
    }

    public static int parseInt(String text, String what) throws ValidationException {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException(what + " must be a whole number.");
        }
    }
}
