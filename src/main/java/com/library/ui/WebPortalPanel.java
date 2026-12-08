package com.library.ui;

import com.library.AppContext;
import com.library.web.WebServer;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.net.URI;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Librarian tab: starts the servlet-based web portal (embedded Tomcat) on the same database. */
public class WebPortalPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private final transient AppContext ctx;
    private final transient WebServer server;
    private final JLabel status = new JLabel("The web portal is stopped.");
    private final JButton toggle = new JButton("Start web portal");
    private final JButton open = new JButton("Open in browser");

    public WebPortalPanel(AppContext ctx) {
        this.ctx = ctx;
        this.server = new WebServer(ctx);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JLabel intro = new JLabel("<html>Members can search the catalogue, borrow and return books from a web browser. "
                + "The portal runs inside this application as servlets on an embedded Tomcat and shares this database.</html>");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(toggle);
        buttons.add(open);
        open.setEnabled(false);
        for (java.awt.Component c : new java.awt.Component[] {intro, buttons, status}) {
            ((javax.swing.JComponent) c).setAlignmentX(LEFT_ALIGNMENT);
            add(c);
        }
        toggle.addActionListener(e -> toggle());
        open.addActionListener(e -> browse());
    }

    private void toggle() {
        boolean starting = !server.isRunning();
        Async.run(this, () -> {
            if (starting) {
                server.start(ctx.config.webPort);
            } else {
                server.stop();
            }
            return server.isRunning();
        }, running -> {
            toggle.setText(running ? "Stop web portal" : "Start web portal");
            open.setEnabled(running);
            status.setText(running ? "Running at " + url() : "The web portal is stopped.");
        }, toggle);
    }

    private String url() {
        return "http://localhost:" + server.port() + "/";
    }

    private void browse() {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url()));
            } else {
                Ui.info(this, "Open " + url() + " in your browser.");
            }
        } catch (java.io.IOException | RuntimeException e) {
            Ui.info(this, "Open " + url() + " in your browser.");
        }
    }
}
