package com.library.web;

import com.library.exception.LibraryException;
import com.library.model.Book;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Public book search with paging. Signed-in members also get a Borrow button on available books. */
public class CatalogServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;
    static final int PAGE_SIZE = 10;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String q = param(req, "q");
        String field = switch (param(req, "field")) {
            case "author" -> "author";
            case "genre" -> "genre";
            default -> "title";
        };
        List<Book> found;
        try {
            found = app().library.searchBooks(field, q);
        } catch (LibraryException e) {
            fail(req, resp, 500, e.getMessage());
            return;
        }
        int pages = Math.max(1, (found.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int pageNo = Math.min(Math.max(1, intParam(req, "page", 1)), pages);
        List<Book> slice = found.subList((pageNo - 1) * PAGE_SIZE, Math.min(found.size(), pageNo * PAGE_SIZE));
        boolean member = currentUser(req).map(SessionUser::isMember).orElse(false);
        String csrf = csrfToken(req);

        StringBuilder html = new StringBuilder("<h1>Catalogue</h1><form class=\"row panel\" method=\"get\" action=\"/catalog\">")
                .append("<div><label for=\"q\">Search</label><input id=\"q\" name=\"q\" value=\"").append(Html.esc(q)).append("\"></div>")
                .append("<div><label for=\"field\">By</label><select id=\"field\" name=\"field\">");
        for (String f : new String[] {"title", "author", "genre"}) {
            html.append("<option value=\"").append(f).append('"').append(f.equals(field) ? " selected" : "").append('>')
                .append(f).append("</option>");
        }
        html.append("</select></div><button type=\"submit\">Search</button></form>");
        html.append("<p class=\"hint\">").append(found.size()).append(" book(s) found</p>");
        html.append("<div class=\"table-wrap\"><table><tr><th>Title</th><th>Author</th><th>Genre</th><th>Available</th>")
            .append(member ? "<th></th>" : "").append("</tr>");
        for (Book b : slice) {
            html.append("<tr><td>").append(Html.esc(b.title())).append("</td><td>").append(Html.esc(b.author()))
                .append("</td><td>").append(Html.esc(b.genre())).append("</td><td>")
                .append(b.availableCopies()).append(" of ").append(b.totalCopies()).append("</td>");
            if (member) {
                html.append("<td>");
                if (b.isAvailable()) {
                    html.append("<form method=\"post\" action=\"/member/borrow\">").append(Html.hiddenToken(csrf))
                        .append("<input type=\"hidden\" name=\"bookId\" value=\"").append(b.id()).append("\">")
                        .append("<button class=\"small\" type=\"submit\">Borrow</button></form>");
                }
                html.append("</td>");
            }
            html.append("</tr>");
        }
        html.append("</table></div>");
        if (pages > 1) {
            html.append("<p>");
            String base = "/catalog?q=" + URLEncoder.encode(q, StandardCharsets.UTF_8) + "&field=" + field + "&page=";
            if (pageNo > 1) {
                html.append("<a href=\"").append(Html.esc(base + (pageNo - 1))).append("\">Previous</a> ");
            }
            html.append("Page ").append(pageNo).append(" of ").append(pages);
            if (pageNo < pages) {
                html.append(" <a href=\"").append(Html.esc(base + (pageNo + 1))).append("\">Next</a>");
            }
            html.append("</p>");
        }
        page(req, resp, 200, "Catalogue", html.toString());
    }
}
