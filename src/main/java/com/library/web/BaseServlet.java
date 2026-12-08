package com.library.web;

import com.library.AppContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;

/**
 * Shared plumbing for every servlet: access to the application, the signed-in user, CSRF tokens,
 * one-time flash messages, redirects and the common error page.
 */
public abstract class BaseServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    static final String USER = "user";
    static final String CSRF = "csrf";
    static final String FLASH = "flash";
    private static final SecureRandom RANDOM = new SecureRandom();

    protected AppContext app() {
        return (AppContext) getServletContext().getAttribute(AppContext.ATTRIBUTE);
    }

    protected static Optional<SessionUser> currentUser(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        return session == null ? Optional.empty() : Optional.ofNullable((SessionUser) session.getAttribute(USER));
    }

    /** The per-session anti-CSRF token; every state-changing form must send it back as {@code _csrf}. */
    protected static String csrfToken(HttpServletRequest req) {
        HttpSession session = req.getSession(true);
        String token = (String) session.getAttribute(CSRF);
        if (token == null) {
            token = newToken();
            session.setAttribute(CSRF, token);
        }
        return token;
    }

    static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    protected static boolean csrfValid(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        String expected = session == null ? null : (String) session.getAttribute(CSRF);
        String sent = req.getParameter("_csrf");
        return expected != null && sent != null
                && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), sent.getBytes(StandardCharsets.UTF_8));
    }

    protected static void flash(HttpServletRequest req, String message, boolean error) {
        req.getSession(true).setAttribute(FLASH, new Html.Flash(message, error));
    }

    private static Html.Flash takeFlash(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Html.Flash flash = (Html.Flash) session.getAttribute(FLASH);
        session.removeAttribute(FLASH);
        return flash;
    }

    protected void page(HttpServletRequest req, HttpServletResponse resp, int status, String title, String body)
            throws IOException {
        SessionUser user = currentUser(req).orElse(null);
        resp.setStatus(status);
        resp.setContentType("text/html;charset=UTF-8");
        resp.getWriter().write(Html.page(title, user, csrfToken(req), takeFlash(req), body));
    }

    protected static void redirect(HttpServletRequest req, HttpServletResponse resp, String path) throws IOException {
        resp.sendRedirect(req.getContextPath() + path);
    }

    /** Hands the request to the shared /error servlet via a RequestDispatcher. */
    protected static void fail(HttpServletRequest req, HttpServletResponse resp, int status, String message)
            throws ServletException, IOException {
        req.setAttribute(ErrorServlet.STATUS, status);
        req.setAttribute(ErrorServlet.MESSAGE, message);
        req.getRequestDispatcher("/error").forward(req, resp);
    }

    protected static String param(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        return v == null ? "" : v.trim();
    }

    protected static int intParam(HttpServletRequest req, String name, int fallback) {
        try {
            return Integer.parseInt(param(req, name));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** A bug in one handler must end in a clean error page, never a stack trace in the browser. */
    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            super.service(req, resp);
        } catch (RuntimeException e) {
            log("Unhandled error for " + req.getMethod() + " " + req.getRequestURI(), e);
            if (!resp.isCommitted()) {
                resp.resetBuffer();
                fail(req, resp, 500, "Something went wrong. Please try again.");
            }
        }
    }
}
