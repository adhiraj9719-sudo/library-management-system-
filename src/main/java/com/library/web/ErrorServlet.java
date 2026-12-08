package com.library.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Shared error page, reached by forwarding. It overrides {@code service} instead of {@code doGet}
 * because a forward keeps the original HTTP method: a failed POST would otherwise get a 405 here.
 */
public class ErrorServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;
    static final String STATUS = "library.error.status";
    static final String MESSAGE = "library.error.message";

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Object status = req.getAttribute(STATUS);
        int code = status instanceof Integer i ? i : 404;
        Object message = req.getAttribute(MESSAGE);
        String text = message == null ? "That page does not exist." : message.toString();
        page(req, resp, code, "Error " + code,
                "<h1>" + (code == 404 ? "Page not found" : "Sorry, something went wrong") + "</h1>"
                        + "<div class=\"panel\"><p>" + Html.esc(text) + "</p><p><a href=\"/\">Back to the home page</a></p></div>");
    }
}
