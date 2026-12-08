package com.library.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

/** POST only, with a CSRF token, so another site cannot sign people out with an image tag. */
public class LogoutServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!csrfValid(req)) {
            fail(req, resp, 403, "Your form expired. Reload the page and try again.");
            return;
        }
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        flash(req, "You have been signed out.", false);
        redirect(req, resp, "/login");
    }
}
