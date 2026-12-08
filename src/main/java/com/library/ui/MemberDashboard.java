package com.library.ui;

import com.library.AppContext;
import com.library.model.Person;

public class MemberDashboard extends DashboardFrame {

    private static final long serialVersionUID = 1L;
    private final MyLoansPanel loans;
    private final int alertsTab = 2;

    public MemberDashboard(AppContext ctx, Person member) {
        super(ctx, member, "Member Dashboard");
        loans = new MyLoansPanel(ctx, member, () -> { });
        tabs.addTab("Catalogue", new CatalogPanel(ctx, member, loans::refresh));
        tabs.addTab("My loans", loans);
        tabs.addTab("Alerts", new AlertsPanel(ctx, member,
                unread -> tabs.setTitleAt(alertsTab, unread > 0 ? "Alerts (" + unread + ")" : "Alerts")));
        tabs.addTab("Account", new AccountPanel(ctx, member, this::signOut));
    }
}
