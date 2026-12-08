package com.library.web;

import com.library.exception.LibraryException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;

/** Streams the inventory as a CSV download. */
public class ReportCsvServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String csv;
        try {
            csv = app().library.inventoryCsv();
        } catch (LibraryException e) {
            fail(req, resp, 500, e.getMessage());
            return;
        }
        resp.setContentType("text/csv;charset=UTF-8");
        resp.setHeader("Content-Disposition", "attachment; filename=\"inventory-" + LocalDate.now() + ".csv\"");
        resp.getWriter().write(csv);
    }
}
