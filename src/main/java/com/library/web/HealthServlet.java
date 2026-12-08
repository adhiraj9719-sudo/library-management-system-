package com.library.web;

import com.library.exception.LibraryException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.lang.management.ManagementFactory;

/** Liveness probe: {@code GET /health} reports whether the database answers. */
public class HealthServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json;charset=UTF-8");
        SessionAuditListener audit = (SessionAuditListener) getServletContext().getAttribute(SessionAuditListener.ATTRIBUTE);
        try {
            int books = app().library.listBooks().size();
            long uptime = ManagementFactory.getRuntimeMXBean().getUptime() / 1000;
            resp.getWriter().write("{\"status\":\"UP\",\"books\":" + books + ",\"activeSessions\":"
                    + (audit == null ? 0 : audit.activeSessions()) + ",\"uptimeSeconds\":" + uptime + "}");
        } catch (LibraryException e) {
            resp.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            resp.getWriter().write("{\"status\":\"DOWN\"}");
        }
    }
}
