package com.library.ui;

import com.library.AppContext;
import com.library.exception.ValidationException;
import java.awt.Component;

/** Self-registration form used from the login window. */
final class RegisterDialog {

    private RegisterDialog() {
    }

    static void show(Component parent, AppContext ctx) {
        String[] v = Ui.form(parent, "Create account", new String[] {"Name", "Email", "Password", "Confirm password"},
                new String[] {"", "", "", ""}, 2, 3);
        if (v == null) {
            return;
        }
        Async.run(parent, () -> {
            if (!v[2].equals(v[3])) {
                throw new ValidationException("The two passwords do not match.");
            }
            return ctx.auth.registerMember(v[0], v[1], v[2]);
        }, member -> Ui.info(parent, "Account created. You can sign in now."));
    }
}
