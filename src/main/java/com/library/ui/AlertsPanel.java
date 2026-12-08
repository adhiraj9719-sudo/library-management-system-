package com.library.ui;

import com.library.AppContext;
import com.library.model.Notification;
import com.library.model.Person;
import java.util.function.IntConsumer;
import javax.swing.Timer;
import static com.library.ui.ListTableModel.column;

/** Member tab: notifications, refreshed every 15 seconds while the window is visible. */
public class AlertsPanel extends TablePanel<Notification> {

    private static final long serialVersionUID = 1L;
    private final transient AppContext ctx;
    private final transient Person member;

    @SuppressWarnings("unchecked")
    public AlertsPanel(AppContext ctx, Person member, IntConsumer onUnreadCount) {
        super(new ListTableModel<Notification>(
                column("When", Object.class, n -> n.createdAt().toLocalDate()),
                column("Message", String.class, Notification::message),
                column("New", String.class, n -> n.read() ? "" : "new")));
        this.ctx = ctx;
        this.member = member;
        onLoaded(rows -> onUnreadCount.accept((int) rows.stream().filter(n -> !n.read()).count()));
        addAction("Mark all read", this::markRead);
        addAction("Refresh", this::refresh);
        Timer poll = new Timer(15_000, e -> {
            if (isShowing()) { // do not query the database for a window nobody is looking at
                refresh();
            }
        });
        poll.start();
        refresh();
    }

    public final void refresh() {
        load(() -> ctx.notifications.findByMember(member.getId()));
    }

    private void markRead() {
        Async.run(this, () -> {
            ctx.notifications.markAllRead(member.getId());
            return null;
        }, ok -> refresh());
    }
}
