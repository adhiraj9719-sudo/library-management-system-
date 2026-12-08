package com.library.web;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Role-based access control in one place. Mapped to /member/*, /librarian/* and /account/*:
 * anonymous visitors go to the sign-in page, and a signed-in user of the wrong role gets a 403.
 */
public class AuthFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        SessionUser user = BaseServlet.currentUser(req).orElse(null);
        if (user == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        String path = req.getServletPath();
        boolean allowed = path.startsWith("/librarian") ? user.isLibrarian()
                : !path.startsWith("/member") || user.isMember();
        if (!allowed) {
            BaseServlet.fail(req, resp, 403, "Your account does not have access to that page.");
            return;
        }
        chain.doFilter(request, response);
    }
}
