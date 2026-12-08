package com.library.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/** The site root: sends each visitor to the right starting page for their role. */
public class HomeServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String target = currentUser(req)
                .map(u -> u.isLibrarian() ? "/librarian" : "/member")
                .orElse("/catalog");
        redirect(req, resp, target);
    }
}
