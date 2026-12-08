package com.library.web;

import com.library.exception.LibraryException;
import com.library.model.LoanRecord;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/** One servlet mapped to three URLs; {@code getServletPath()} says which action was requested. */
public class MemberActionServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!csrfValid(req)) {
            fail(req, resp, 403, "Your form expired. Reload the page and try again.");
            return;
        }
        SessionUser me = currentUser(req).orElseThrow();
        try {
            switch (req.getServletPath()) {
                case "/member/borrow" -> {
                    LoanRecord loan = app().library.borrow(me.id(), intParam(req, "bookId", -1));
                    flash(req, "Borrowed '" + loan.bookTitle() + "'. Please return it by " + loan.dueDate() + ".", false);
                }
                case "/member/return" -> {
                    app().library.giveBack(intParam(req, "loanId", -1), me.id());
                    flash(req, "Thank you, the book has been returned.", false);
                }
                case "/member/alerts-read" -> app().notifications.markAllRead(me.id());
                default -> {
                    fail(req, resp, 404, "Unknown action.");
                    return;
                }
            }
        } catch (LibraryException e) {
            flash(req, e.getMessage(), true);
        }
        redirect(req, resp, "/member");
    }
}
