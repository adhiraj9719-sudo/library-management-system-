package com.library.web;

import com.library.AppContext;
import com.library.exception.LibraryException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.connector.Connector;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.http.Rfc6265CookieProcessor;

/** Starts and stops an embedded Tomcat (a real servlet container) hosting the servlets. */
public final class WebServer {

    private final AppContext app;
    private Tomcat tomcat;
    private int port;

    public WebServer(AppContext app) {
        this.app = app;
    }

    /** @param requestedPort 0 picks any free port (used by the tests) */
    public synchronized void start(int requestedPort) throws LibraryException {
        if (tomcat != null) {
            return;
        }
        try {
            Path base = Files.createTempDirectory("library-web");
            Tomcat t = new Tomcat();
            t.setBaseDir(base.toString());
            t.setPort(requestedPort);
            Connector connector = t.getConnector();
            connector.setProperty("address", app.config.webBindAddress);
            Context context = t.addContext("", base.toString());
            Rfc6265CookieProcessor cookies = new Rfc6265CookieProcessor();
            cookies.setSameSiteCookies("lax");               // belt and braces with the SessionCookieConfig setting
            context.setCookieProcessor(cookies);
            context.addServletContainerInitializer(new WebAppInitializer(app), Set.of());
            t.start();
            this.tomcat = t;
            this.port = connector.getLocalPort();
        } catch (IOException | LifecycleException e) {
            throw new LibraryException("Could not start the web portal: " + e.getMessage(), e);
        }
    }

    public synchronized void stop() {
        if (tomcat == null) {
            return;
        }
        try {
            tomcat.stop();
            tomcat.destroy();
        } catch (LifecycleException e) {
            System.getLogger(WebServer.class.getName()).log(System.Logger.Level.WARNING, "Stopping the web portal failed", e);
        } finally {
            tomcat = null;
        }
    }

    public synchronized boolean isRunning() {
        return tomcat != null;
    }

    public synchronized int port() {
        return port;
    }
}
