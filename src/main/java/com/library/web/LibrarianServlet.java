package com.library.web;

import com.library.exception.LibraryException;
import com.library.model.Book;
import com.library.model.LoanRecord;
import com.library.service.LibraryService.Report;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/** Librarian dashboard (GET) and the "run due-date check now" action (POST). */
public class LibrarianServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Report report;
        List<LoanRecord> active;
        try {
            report = app().library.report();
            active = app().library.allLoans().stream().filter(LoanRecord::isActive).toList();
        } catch (LibraryException e) {
            fail(req, resp, 500, e.getMessage());
            return;
        }
        LocalDate today = LocalDate.now();
        StringBuilder html = new StringBuilder("<h1>Dashboard</h1><div class=\"stats\">")
                .append(stat("Titles", report.titles())).append(stat("Copies", report.copies()))
                .append(stat("Available", report.available())).append(stat("Active loans", report.activeLoans()))
                .append(stat("Overdue", report.overdue())).append("</div>");
        html.append("<p><a class=\"btn\" href=\"/librarian/report.csv\">Download inventory (CSV)</a></p>");
        html.append("<form method=\"post\" action=\"/librarian\">").append(Html.hiddenToken(csrfToken(req)))
            .append("<button class=\"small\" type=\"submit\">Run due-date check now</button></form>");

        html.append("<h2>Titles per genre</h2><div class=\"panel\">");
        report.titlesPerGenre().forEach((genre, n) -> html.append("<p>").append(Html.esc(genre)).append(": ").append(n).append("</p>"));
        html.append("</div><h2>Out of stock</h2><div class=\"panel\">");
        if (report.outOfStock().isEmpty()) {
            html.append("<p class=\"hint\">Every title has a copy on the shelf.</p>");
        }
        for (Book b : report.outOfStock()) {
            html.append("<p>").append(Html.esc(b.title())).append(" – ").append(Html.esc(b.author())).append("</p>");
        }
        html.append("</div><h2>Books on loan</h2><div class=\"table-wrap\"><table><tr><th>Book</th><th>Member</th><th>Due</th><th>Status</th></tr>");
        for (LoanRecord l : active) {
            html.append("<tr><td>").append(Html.esc(l.bookTitle())).append("</td><td>").append(Html.esc(l.memberName()))
                .append("</td><td>").append(l.dueDate()).append("</td><td>").append(l.status(today)).append("</td></tr>");
        }
        html.append("</table></div>");
        page(req, resp, 200, "Dashboard", html.toString());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!csrfValid(req)) {
            fail(req, resp, 403, "Your form expired. Reload the page and try again.");
            return;
        }
        try {
            int created = app().notifier.runOnce();
            flash(req, created + " reminder(s) created.", false);
        } catch (LibraryException e) {
            flash(req, e.getMessage(), true);
        }
        redirect(req, resp, "/librarian");
    }

    private static String stat(String label, int value) {
        return "<div class=\"stat\"><b>" + value + "</b>" + Html.esc(label) + "</div>";
    }
}
