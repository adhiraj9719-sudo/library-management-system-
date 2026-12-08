package com.library.web;

import com.library.exception.LibraryException;
import com.library.model.Person;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

public class LoginServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (currentUser(req).isPresent()) {
            redirect(req, resp, "/");
            return;
        }
        page(req, resp, 200, "Sign in", "<h1>Sign in</h1><div class=\"panel\">"
                + "<form method=\"post\" action=\"/login\">" + Html.hiddenToken(csrfToken(req))
                + "<label for=\"email\">Email</label><input id=\"email\" name=\"email\" type=\"email\" required autocomplete=\"username\">"
                + "<label for=\"password\">Password</label><input id=\"password\" name=\"password\" type=\"password\" required autocomplete=\"current-password\">"
                + "<p><button type=\"submit\">Sign in</button></p></form>"
                + "<p class=\"hint\">New here? <a href=\"/register\">Create an account</a></p></div>");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!csrfValid(req)) {
            fail(req, resp, 403, "Your form expired. Go back, reload the page and try again.");
            return;
        }
        try {
            Person person = app().auth.login(param(req, "email"), req.getParameter("password"));
            req.changeSessionId(); // a new session id after sign-in defeats session fixation
            HttpSession session = req.getSession();
            session.setAttribute(USER, SessionUser.of(person));
            session.setAttribute(CSRF, newToken());
            redirect(req, resp, "/");
        } catch (LibraryException e) {
            flash(req, e.getMessage(), true);
            redirect(req, resp, "/login");
        }
    }
}
