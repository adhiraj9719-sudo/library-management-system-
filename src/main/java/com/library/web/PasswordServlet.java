package com.library.web;

import com.library.exception.LibraryException;
import com.library.exception.ValidationException;
import com.library.security.PasswordPolicy;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/** Change-password page for any signed-in user (members and librarians alike). */
public class PasswordServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = currentUser(req).orElseThrow();
        page(req, resp, 200, "Account", "<h1>Account</h1><p class=\"hint\">Signed in as " + Html.esc(me.email()) + "</p>"
                + "<div class=\"panel\"><h2>Change password</h2><form method=\"post\" action=\"/account/password\">"
                + Html.hiddenToken(csrfToken(req))
                + "<label for=\"current\">Current password</label><input id=\"current\" name=\"current\" type=\"password\" required autocomplete=\"current-password\">"
                + "<label for=\"password\">New password</label><input id=\"password\" name=\"password\" type=\"password\" required maxlength=\"72\" autocomplete=\"new-password\">"
                + "<p class=\"hint\">" + Html.esc(PasswordPolicy.HINT) + "</p>"
                + "<label for=\"confirm\">Confirm new password</label><input id=\"confirm\" name=\"confirm\" type=\"password\" required maxlength=\"72\" autocomplete=\"new-password\">"
                + "<p><button type=\"submit\">Change password</button></p></form></div>");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!csrfValid(req)) {
            fail(req, resp, 403, "Your form expired. Reload the page and try again.");
            return;
        }
        SessionUser me = currentUser(req).orElseThrow();
        try {
            String next = req.getParameter("password");
            if (next == null || !next.equals(req.getParameter("confirm"))) {
                throw new ValidationException("The new password and its confirmation do not match.");
            }
            app().auth.changePassword(me.id(), req.getParameter("current"), next);
            flash(req, "Password changed.", false);
        } catch (LibraryException e) {
            flash(req, e.getMessage(), true);
        }
        redirect(req, resp, "/account/password");
    }
}
