package com.library.config;

import com.library.exception.LibraryException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/**
 * All settings in one immutable object. Values come from a properties file, and any key can be
 * overridden by an environment variable named LIBRARY_ + the key in upper case, for example
 * {@code db.url} -> {@code LIBRARY_DB_URL}.
 */
public final class AppConfig {

    /** Self-contained in-memory database used by demo mode and the tests. */
    public static final String H2_MEMORY_URL = "jdbc:h2:mem:%s;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";

    public final String dbUrl;
    public final String dbUser;
    public final String dbPassword;
    public final int loanDays;
    public final int maxActiveLoans;
    public final int webPort;
    public final String webBindAddress;
    public final boolean cookieSecure;
    public final int pbkdf2Iterations;
    public final int maxFailedLogins;
    public final int lockoutMinutes;
    public final String adminName;
    public final String adminEmail;
    public final String adminPassword;
    public final boolean demo;

    private AppConfig(Properties p, boolean demo) {
        this.demo = demo;
        this.dbUrl = text(p, "db.url", "");
        this.dbUser = text(p, "db.user", "");
        this.dbPassword = text(p, "db.password", "");
        this.loanDays = number(p, "app.loan-days", 14);
        this.maxActiveLoans = number(p, "app.max-active-loans", 5);
        this.webPort = number(p, "web.port", 8080);
        this.webBindAddress = text(p, "web.bind-address", "127.0.0.1");
        this.cookieSecure = Boolean.parseBoolean(text(p, "web.cookie-secure", "false"));
        this.pbkdf2Iterations = number(p, "security.pbkdf2-iterations", 600_000);
        this.maxFailedLogins = number(p, "security.max-failed-logins", 5);
        this.lockoutMinutes = number(p, "security.lockout-minutes", 15);
        this.adminName = text(p, "admin.name", "Head Librarian");
        this.adminEmail = text(p, "admin.email", "admin@library.local");
        this.adminPassword = text(p, "admin.password", "");
    }

    /** Reads {@code file}; a missing file gets a message that says how to create it. */
    public static AppConfig load(Path file) throws LibraryException {
        Properties p = new Properties();
        if (Files.isReadable(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                p.load(in);
            } catch (IOException e) {
                throw new LibraryException("Could not read " + file + ": " + e.getMessage(), e);
            }
        }
        AppConfig config = new AppConfig(p, false);
        if (config.dbUrl.isBlank()) {
            throw new LibraryException("No database is configured. Copy db.properties.example to "
                    + file + " and fill in your MySQL details, or start with --demo to try the app "
                    + "with a temporary in-memory database.");
        }
        return config;
    }

    /** Temporary in-memory database with sample data and well-known logins. For trying the app only. */
    public static AppConfig demo() {
        Properties p = new Properties();
        p.setProperty("db.url", String.format(H2_MEMORY_URL, "librarydemo"));
        p.setProperty("db.user", "sa");
        p.setProperty("admin.password", "Stacks-Desk-2026-Demo");
        return new AppConfig(p, true);
    }

    /** Fast settings for tests: cheap password hashing, a low lockout threshold, a private database. */
    public static AppConfig forTests(String databaseName) {
        Properties p = new Properties();
        p.setProperty("db.url", String.format(H2_MEMORY_URL, databaseName));
        p.setProperty("db.user", "sa");
        p.setProperty("security.pbkdf2-iterations", "1000");
        p.setProperty("security.max-failed-logins", "3");
        p.setProperty("app.max-active-loans", "2");
        p.setProperty("admin.password", "Quill-Ledger-Test-42");
        p.setProperty("web.port", "0");
        return new AppConfig(p, false);
    }

    private static String text(Properties p, String key, String fallback) {
        String env = System.getenv("LIBRARY_" + key.toUpperCase(Locale.ROOT).replaceAll("[.-]", "_"));
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        return p.getProperty(key, fallback).trim();
    }

    private static int number(Properties p, String key, int fallback) {
        String value = text(p, key, String.valueOf(fallback));
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Setting " + key + " must be a whole number but was '" + value + "'");
        }
    }
}
