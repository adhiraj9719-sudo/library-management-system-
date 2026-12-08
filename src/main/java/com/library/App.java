package com.library;

import com.library.config.AppConfig;
import com.library.exception.LibraryException;
import com.library.ui.LoginFrame;
import com.library.web.WebServer;
import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.util.Arrays;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Entry point.
 * <pre>
 *   java -jar library.jar            desktop app, MySQL from db.properties
 *   java -jar library.jar --demo     desktop app, temporary in-memory database with sample data
 *   java -jar library.jar --web      web portal only (no window), for servers and demos
 * </pre>
 */
public final class App {

    private App() {
    }

    public static void main(String[] args) {
        boolean demo = Arrays.asList(args).contains("--demo");
        boolean webOnly = Arrays.asList(args).contains("--web");
        AppContext ctx;
        try {
            AppConfig config = demo ? AppConfig.demo() : AppConfig.load(Path.of(System.getProperty("library.config", "db.properties")));
            ctx = AppContext.create(config);
            Seeder.ensureLibrarian(ctx);
            if (demo) {
                Seeder.demoData(ctx);
            }
            ctx.notifier.start();
        } catch (LibraryException | RuntimeException e) {
            fatal(e.getMessage());
            return;
        }
        if (webOnly) {
            startWebOnly(ctx);
        } else if (GraphicsEnvironment.isHeadless()) {
            fatal("No display is available. Use --web to run the web portal without a window.");
        } else {
            AppContext app = ctx;
            SwingUtilities.invokeLater(() -> {
                try {
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                } catch (Exception ignored) {
                    // The default look and feel is fine.
                }
                new LoginFrame(app).setVisible(true);
            });
        }
    }

    private static void startWebOnly(AppContext ctx) {
        WebServer server = new WebServer(ctx);
        try {
            server.start(ctx.config.webPort);
        } catch (LibraryException e) {
            fatal(e.getMessage());
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        System.out.println("Web portal running at http://localhost:" + server.port() + "/  (Ctrl+C to stop)");
    }

    private static void fatal(String message) {
        System.err.println(message);
        if (!GraphicsEnvironment.isHeadless()) {
            JOptionPane.showMessageDialog(null, message, "Library Management System", JOptionPane.ERROR_MESSAGE);
        }
        System.exit(1);
    }
}
