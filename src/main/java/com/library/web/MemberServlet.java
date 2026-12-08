package com.library.web;

import com.library.exception.LibraryException;
import com.library.model.LoanRecord;
import com.library.model.Notification;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/** A member's own page: their loans (with Return buttons) and their alerts. */
public class MemberServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        SessionUser me = currentUser(req).orElseThrow();
        List<LoanRecord> loans;
        List<Notification> alerts;
        try {
            loans = app().library.loansOf(me.id());
            alerts = app().notifications.findByMember(me.id());
        } catch (LibraryException e) {
            fail(req, resp, 500, e.getMessage());
            return;
        }
        String csrf = csrfToken(req);
        LocalDate today = LocalDate.now();
        StringBuilder html = new StringBuilder("<h1>My books</h1><div class=\"table-wrap\"><table>"
                + "<tr><th>Title</th><th>Borrowed</th><th>Due</th><th>Status</th><th></th></tr>");
        for (LoanRecord l : loans) {
            html.append("<tr><td>").append(Html.esc(l.bookTitle())).append("</td><td>").append(l.borrowDate())
                .append("</td><td>").append(l.dueDate()).append("</td><td>").append(l.status(today)).append("</td><td>");
            if (l.isActive()) {
                html.append("<form method=\"post\" action=\"/member/return\">").append(Html.hiddenToken(csrf))
                    .append("<input type=\"hidden\" name=\"loanId\" value=\"").append(l.id()).append("\">")
                    .append("<button class=\"small\" type=\"submit\">Return</button></form>");
            }
            html.append("</td></tr>");
        }
        html.append("</table></div>");
        if (loans.isEmpty()) {
            html.append("<p class=\"hint\">You have not borrowed anything yet. <a href=\"/catalog\">Browse the catalogue</a>.</p>");
        }
        html.append("<h2>Alerts</h2><div class=\"panel\">");
        if (alerts.isEmpty()) {
            html.append("<p class=\"hint\">No alerts.</p>");
        }
        for (Notification n : alerts) {
            html.append("<p>").append(n.read() ? "" : "<b>New</b> ").append(n.createdAt().toLocalDate()).append(" – ")
                .append(Html.esc(n.message())).append("</p>");
        }
        html.append("<form method=\"post\" action=\"/member/alerts-read\">").append(Html.hiddenToken(csrf))
            .append("<button class=\"small\" type=\"submit\">Mark all read</button></form></div>");
        page(req, resp, 200, "My books", html.toString());
    }
}
