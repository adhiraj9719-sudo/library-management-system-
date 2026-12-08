package com.library.web;

import com.library.exception.LibraryException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

public class RegisterServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        form(req, resp, 200, "", "");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!csrfValid(req)) {
            fail(req, resp, 403, "Your form expired. Go back, reload the page and try again.");
            return;
        }
        String name = param(req, "name");
        String email = param(req, "email");
        try {
            String password = req.getParameter("password");
            if (password == null || !password.equals(req.getParameter("confirm"))) {
                throw new com.library.exception.ValidationException("The two passwords do not match.");
            }
            app().auth.registerMember(name, email, password);
            flash(req, "Account created. You can sign in now.", false);
            redirect(req, resp, "/login");
        } catch (LibraryException e) {
            flash(req, e.getMessage(), true);
            form(req, resp, 400, name, email);
        }
    }

    private void form(HttpServletRequest req, HttpServletResponse resp, int status, String name, String email)
            throws IOException {
        page(req, resp, status, "Register", "<h1>Create an account</h1><div class=\"panel\">"
                + "<form method=\"post\" action=\"/register\">" + Html.hiddenToken(csrfToken(req))
                + "<label for=\"name\">Name</label><input id=\"name\" name=\"name\" required maxlength=\"100\" value=\"" + Html.esc(name) + "\">"
                + "<label for=\"email\">Email</label><input id=\"email\" name=\"email\" type=\"email\" required maxlength=\"150\" value=\"" + Html.esc(email) + "\">"
                + "<label for=\"password\">Password</label><input id=\"password\" name=\"password\" type=\"password\" required maxlength=\"72\" autocomplete=\"new-password\">"
                + "<p class=\"hint\">" + Html.esc(com.library.security.PasswordPolicy.HINT) + "</p>"
                + "<label for=\"confirm\">Confirm password</label><input id=\"confirm\" name=\"confirm\" type=\"password\" required maxlength=\"72\" autocomplete=\"new-password\">"
                + "<p><button type=\"submit\">Create account</button></p></form></div>");
    }
}
