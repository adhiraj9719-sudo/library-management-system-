package com.library.ui;

import com.library.AppContext;
import com.library.model.Person;
import java.awt.Dimension;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

/** Common window for both roles: a resizable tabbed frame with a sign-out action. */
abstract class DashboardFrame extends JFrame {

    private static final long serialVersionUID = 1L;
    protected final transient AppContext ctx;
    protected final transient Person person;
    protected final JTabbedPane tabs = new JTabbedPane();

    DashboardFrame(AppContext ctx, Person person, String role) {
        super(role + " - " + person.getName());
        this.ctx = ctx;
        this.person = person;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(720, 480));
        setSize(1000, 640);
        setLocationRelativeTo(null);
        setContentPane(tabs);
    }

    protected void signOut() {
        dispose();
        SwingUtilities.invokeLater(() -> new LoginFrame(ctx).setVisible(true));
    }
}
