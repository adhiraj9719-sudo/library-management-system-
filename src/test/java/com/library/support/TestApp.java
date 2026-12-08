package com.library.support;

import com.library.AppContext;
import com.library.Seeder;
import com.library.config.AppConfig;
import com.library.exception.LibraryException;
import java.util.UUID;

/** Builds a complete application on a private in-memory H2 database (MySQL compatibility mode). */
public final class TestApp {

    public static final String ADMIN_EMAIL = "admin@library.local";
    public static final String ADMIN_PASSWORD = "Quill-Ledger-Test-42";
    public static final String STRONG = "Maple-Orbit-731";

    private TestApp() {
    }

    public static AppContext create() throws LibraryException {
        AppContext ctx = AppContext.create(AppConfig.forTests("t" + UUID.randomUUID().toString().replace("-", "")));
        Seeder.ensureLibrarian(ctx);
        return ctx;
    }
}
