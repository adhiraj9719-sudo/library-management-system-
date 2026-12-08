package com.library.web;

import com.library.exception.LibraryException;
import com.library.model.Book;
import com.library.util.Json;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

/** Read-only JSON API: {@code GET /api/books?q=java&field=title}. */
public class BookApiServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json;charset=UTF-8");
        try {
            List<Book> found = app().library.searchBooks(param(req, "field"), param(req, "q"));
            String items = found.stream().map(b -> "{\"id\":" + b.id()
                    + ",\"title\":" + Json.quote(b.title())
                    + ",\"author\":" + Json.quote(b.author())
                    + ",\"genre\":" + Json.quote(b.genre())
                    + ",\"available\":" + b.availableCopies()
                    + ",\"total\":" + b.totalCopies() + "}").collect(Collectors.joining(","));
            resp.getWriter().write("{\"count\":" + found.size() + ",\"books\":[" + items + "]}");
        } catch (LibraryException e) {
            resp.setStatus(500);
            resp.getWriter().write("{\"error\":" + Json.quote(e.getMessage()) + "}");
        }
    }
}
