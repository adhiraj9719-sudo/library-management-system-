package com.library;

import com.library.exception.LibraryException;
import com.library.security.PasswordGenerator;
import java.util.logging.Logger;

/** First-run data: the librarian account, and (demo mode only) sample books and a sample member. */
public final class Seeder {

    public static final String DEMO_MEMBER_EMAIL = "member@library.local";
    public static final String DEMO_MEMBER_PASSWORD = "Stacks-Reader-2026";

    private static final Logger LOG = Logger.getLogger(Seeder.class.getName());

    private Seeder() {
    }

    /**
     * Creates the librarian if none exists. With no password configured a random one is generated and
     * printed once; a configured one must satisfy the password policy, otherwise start-up stops.
     */
    public static void ensureLibrarian(AppContext ctx) throws LibraryException {
        if (ctx.users.existsLibrarian()) {
            return;
        }
        String configured = ctx.config.adminPassword;
        boolean generated = configured.isBlank();
        String password = generated ? PasswordGenerator.generate() : configured;
        try {
            ctx.auth.createLibrarian(ctx.config.adminName, ctx.config.adminEmail, password);
        } catch (LibraryException e) {
            if (generated) {
                throw e;
            }
            throw new LibraryException("admin.password cannot be used: " + e.getMessage()
                    + " Set a stronger value, or leave it empty to have one generated.", e);
        }
        if (generated) {
            LOG.warning(() -> "\n------------------------------------------------------------------\n"
                    + "Created the librarian account with a generated password:\n"
                    + "    email:    " + ctx.config.adminEmail + "\n"
                    + "    password: " + password + "\n"
                    + "This is the only time it is shown. Sign in and change it.\n"
                    + "------------------------------------------------------------------");
        }
    }

    public static void demoData(AppContext ctx) throws LibraryException {
        if (ctx.books.findAll().isEmpty()) {
            ctx.library.addBook("The Left Hand of Darkness", "Ursula K. Le Guin", "Science Fiction", 3);
            ctx.library.addBook("Kitchen", "Banana Yoshimoto", "Fiction", 2);
            ctx.library.addBook("Sapiens", "Yuval Noah Harari", "History", 4);
            ctx.library.addBook("The Pragmatic Programmer", "Andrew Hunt", "Technology", 2);
            ctx.library.addBook("Clean Code", "Robert C. Martin", "Technology", 3);
            ctx.library.addBook("A Brief History of Time", "Stephen Hawking", "Science", 2);
            ctx.library.addBook("Pride and Prejudice", "Jane Austen", "Classic", 5);
            ctx.library.addBook("The Hobbit", "J.R.R. Tolkien", "Fantasy", 3);
        }
        if (ctx.users.findByEmail(DEMO_MEMBER_EMAIL).isEmpty()) {
            ctx.auth.registerMember("Demo Member", DEMO_MEMBER_EMAIL, DEMO_MEMBER_PASSWORD);
        }
    }
}
