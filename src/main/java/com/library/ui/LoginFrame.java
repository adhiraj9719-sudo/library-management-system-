package com.library.ui;

import com.library.AppContext;
import com.library.exception.LibraryException;
import com.library.model.Librarian;
import com.library.model.Person;
import com.library.Seeder;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

/** Sign-in window. Hashing is deliberately slow, so the check runs in the background. */
public class LoginFrame extends JFrame {

    private static final long serialVersionUID = 1L;
    private final transient AppContext ctx;
    private final JTextField email = new JTextField(22);
    private final JPasswordField password = new JPasswordField(22);
    private final JLabel message = new JLabel(" ");
    private final JButton signIn = new JButton("Sign in");
    private final JButton register = new JButton("Create account");

    public LoginFrame(AppContext ctx) {
        super("Library Management System");
        this.ctx = ctx;
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new EmptyBorder(18, 22, 18, 22));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 4, 5, 4);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2;
        JLabel title = new JLabel("Library Management System");
        title.setFont(title.getFont().deriveFont(java.awt.Font.BOLD, title.getFont().getSize2D() + 6f));
        form.add(title, c);
        c.gridwidth = 1; c.gridy = 1; c.weightx = 0; form.add(new JLabel("Email:"), c);
        c.gridx = 1; c.weightx = 1; form.add(email, c);
        c.gridx = 0; c.gridy = 2; c.weightx = 0; form.add(new JLabel("Password:"), c);
        c.gridx = 1; c.weightx = 1; form.add(password, c);
        c.gridx = 1; c.gridy = 3; form.add(signIn, c);
        c.gridy = 4; form.add(register, c);
        c.gridx = 0; c.gridy = 5; c.gridwidth = 2;
        message.setForeground(new java.awt.Color(0xB23A2E));
        form.add(message, c);
        if (ctx.config.demo) {
            c.gridy = 6;
            form.add(new JLabel("<html><small>Demo mode: " + ctx.config.adminEmail + " / " + ctx.config.adminPassword
                    + "<br>or " + Seeder.DEMO_MEMBER_EMAIL + " / " + Seeder.DEMO_MEMBER_PASSWORD + "</small></html>"), c);
        }
        setContentPane(form);
        getRootPane().setDefaultButton(signIn);            // Enter signs in
        signIn.setMnemonic(KeyEvent.VK_S);
        signIn.addActionListener(e -> signIn());
        register.addActionListener(e -> RegisterDialog.show(this, ctx));
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(null);
    }

    private void signIn() {
        String e = email.getText();
        String p = new String(password.getPassword());
        message.setText("Signing in...");
        Async.runWithErrors(this, () -> ctx.auth.login(e, p), this::open, ex -> {
            password.setText("");
            message.setText(ex instanceof LibraryException ? ex.getMessage() : "Unexpected problem: " + ex);
            message.setSize(getWidth() - 20, message.getHeight());
        }, email, password, signIn, register);
    }

    private void open(Person person) {
        javax.swing.JFrame next = person instanceof Librarian
                ? new LibrarianDashboard(ctx, person)
                : new MemberDashboard(ctx, person);
        next.setVisible(true);
        dispose();
    }
}
