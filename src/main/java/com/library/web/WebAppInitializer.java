package com.library.web;

import com.library.AppContext;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.ServletContainerInitializer;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.SessionCookieConfig;
import java.util.EnumSet;
import java.util.Set;

/**
 * The web application's "web.xml in Java": the container calls {@link #onStartup} once and everything
 * (session settings, listeners, filters, servlets and their URLs) is registered through the standard
 * Servlet API, with no framework involved.
 */
public class WebAppInitializer implements ServletContainerInitializer {

    private final AppContext app;

    public WebAppInitializer(AppContext app) {
        this.app = app;
    }

    @Override
    public void onStartup(Set<Class<?>> classes, ServletContext sc) throws ServletException {
        sc.setAttribute(AppContext.ATTRIBUTE, app);          // shared with every servlet
        sc.setSessionTimeout(30);                            // minutes
        SessionCookieConfig cookie = sc.getSessionCookieConfig();
        cookie.setHttpOnly(true);                            // not readable from JavaScript
        cookie.setSecure(app.config.cookieSecure);           // HTTPS only when deployed behind TLS
        cookie.setAttribute("SameSite", "Lax");              // not sent on cross-site POSTs

        SessionAuditListener audit = new SessionAuditListener();
        sc.setAttribute(SessionAuditListener.ATTRIBUTE, audit);
        sc.addListener(audit);

        // Filters run in the order they are declared.
        sc.addFilter("securityHeaders", new SecurityHeadersFilter())
          .addMappingForUrlPatterns(EnumSet.of(DispatcherType.REQUEST, DispatcherType.FORWARD), false, "/*");
        sc.addFilter("auth", new AuthFilter())
          .addMappingForUrlPatterns(EnumSet.of(DispatcherType.REQUEST), false, "/member", "/member/*", "/librarian", "/librarian/*", "/account/*");

        map(sc, "home", new HomeServlet(), "");
        map(sc, "login", new LoginServlet(), "/login");
        map(sc, "logout", new LogoutServlet(), "/logout");
        map(sc, "register", new RegisterServlet(), "/register");
        map(sc, "catalog", new CatalogServlet(), "/catalog");
        map(sc, "booksApi", new BookApiServlet(), "/api/books");
        map(sc, "member", new MemberServlet(), "/member");
        map(sc, "memberActions", new MemberActionServlet(), "/member/borrow", "/member/return", "/member/alerts-read");
        map(sc, "password", new PasswordServlet(), "/account/password");
        map(sc, "librarian", new LibrarianServlet(), "/librarian");
        map(sc, "reportCsv", new ReportCsvServlet(), "/librarian/report.csv");
        map(sc, "health", new HealthServlet(), "/health");
        map(sc, "error", new ErrorServlet(), "/error");
    }

    private static void map(ServletContext sc, String name, jakarta.servlet.Servlet servlet, String... patterns) {
        sc.addServlet(name, servlet).addMapping(patterns);
    }
}
