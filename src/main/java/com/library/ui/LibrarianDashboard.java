package com.library.ui;

import com.library.AppContext;
import com.library.model.Person;

public class LibrarianDashboard extends DashboardFrame {

    private static final long serialVersionUID = 1L;

    public LibrarianDashboard(AppContext ctx, Person librarian) {
        super(ctx, librarian, "Librarian Dashboard");
        tabs.addTab("Books", new BooksPanel(ctx));
        tabs.addTab("Members", new MembersPanel(ctx));
        tabs.addTab("Loans", new LoansPanel(ctx));
        tabs.addTab("Reports", new ReportsPanel(ctx));
        tabs.addTab("Web portal", new WebPortalPanel(ctx));
        tabs.addTab("Account", new AccountPanel(ctx, librarian, this::signOut));
    }
}
