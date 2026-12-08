package com.library.ui;

import com.library.AppContext;
import com.library.model.Person;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

/** Tab for both roles: edit name and email, change password. */
public class AccountPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    public AccountPanel(AppContext ctx, Person person, Runnable onSignOut) {
        super(new GridBagLayout());
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JTextField name = new JTextField(person.getName(), 24);
        JTextField email = new JTextField(person.getEmail(), 24);
        JButton save = new JButton("Save profile");
        JButton password = new JButton("Change password...");
        JButton signOut = new JButton("Sign out");

        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.LINE_START;
        c.gridx = 0; c.gridy = 0; add(new JLabel("Name:"), c);
        c.gridx = 1; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1; add(name, c);
        c.gridx = 0; c.gridy = 1; c.fill = GridBagConstraints.NONE; c.weightx = 0; add(new JLabel("Email:"), c);
        c.gridx = 1; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1; add(email, c);
        c.gridx = 1; c.gridy = 2; c.fill = GridBagConstraints.NONE; add(save, c);
        c.gridy = 3; add(password, c);
        c.gridy = 4; add(signOut, c);
        c.gridy = 5; c.weighty = 1; add(new JPanel(), c); // spacer keeps the form at the top when the window grows

        save.addActionListener(e -> {
            String n = name.getText();
            String m = email.getText();
            Async.run(this, () -> {
                ctx.auth.updateProfile(person.getId(), n, m);
                return null;
            }, ok -> Ui.info(this, "Profile saved. Use the new email next time you sign in."), save);
        });
        password.addActionListener(e -> {
            String[] v = Ui.form(this, "Change password",
                    new String[] {"Current password", "New password", "Confirm new password"}, null, 0, 1, 2);
            if (v == null) {
                return;
            }
            Async.run(this, () -> {
                if (!v[1].equals(v[2])) {
                    throw new com.library.exception.ValidationException("The new password and its confirmation do not match.");
                }
                ctx.auth.changePassword(person.getId(), v[0], v[1]);
                return null;
            }, ok -> Ui.info(this, "Password changed."), password);
        });
        signOut.addActionListener(e -> onSignOut.run());
    }
}
