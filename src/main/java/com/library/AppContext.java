package com.library;

import com.library.config.AppConfig;
import com.library.dao.BookDAO;
import com.library.dao.LoanDAO;
import com.library.dao.NotificationDAO;
import com.library.dao.UserDAO;
import com.library.dao.jdbc.Database;
import com.library.dao.jdbc.JdbcBookDAO;
import com.library.dao.jdbc.JdbcLoanDAO;
import com.library.dao.jdbc.JdbcNotificationDAO;
import com.library.dao.jdbc.JdbcUserDAO;
import com.library.dao.jdbc.SchemaLoader;
import com.library.exception.LibraryException;
import com.library.security.LoginAttemptTracker;
import com.library.security.PasswordHasher;
import com.library.service.AuthService;
import com.library.service.DueDateNotifier;
import com.library.service.LibraryService;
import java.time.Clock;
import java.time.Duration;

/** Wires the layers together once; the Swing windows and the servlets both receive this object. */
public final class AppContext {

    /** Key under which the servlet container's ServletContext holds the shared instance. */
    public static final String ATTRIBUTE = AppContext.class.getName();

    public final AppConfig config;
    public final Database database;
    public final BookDAO books;
    public final UserDAO users;
    public final LoanDAO loans;
    public final NotificationDAO notifications;
    public final AuthService auth;
    public final LibraryService library;
    public final DueDateNotifier notifier;

    private AppContext(AppConfig config) {
        this.config = config;
        this.database = new Database(config.dbUrl, config.dbUser, config.dbPassword);
        this.books = new JdbcBookDAO(database);
        this.users = new JdbcUserDAO(database);
        this.loans = new JdbcLoanDAO(database);
        this.notifications = new JdbcNotificationDAO(database);
        PasswordHasher hasher = new PasswordHasher(config.pbkdf2Iterations);
        LoginAttemptTracker attempts = new LoginAttemptTracker(
                config.maxFailedLogins, Duration.ofMinutes(config.lockoutMinutes), Clock.systemUTC());
        this.auth = new AuthService(users, hasher, attempts, config.lockoutMinutes);
        this.library = new LibraryService(books, users, loans, notifications, config.loanDays, config.maxActiveLoans);
        this.notifier = new DueDateNotifier(loans, notifications, Clock.systemDefaultZone());
    }

    /** Connects, creates missing tables and returns a ready context. */
    public static AppContext create(AppConfig config) throws LibraryException {
        AppContext ctx = new AppContext(config);
        SchemaLoader.apply(ctx.database);
        return ctx;
    }
}
