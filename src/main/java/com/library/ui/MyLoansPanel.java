package com.library.ui;

import com.library.AppContext;
import com.library.model.LoanRecord;
import com.library.model.Person;
import java.time.LocalDate;
import static com.library.ui.ListTableModel.column;

/** Member tab: loan history with a Return button. */
public class MyLoansPanel extends TablePanel<LoanRecord> {

    private static final long serialVersionUID = 1L;
    private final transient AppContext ctx;
    private final transient Person member;
    private final transient Runnable onReturned;

    @SuppressWarnings("unchecked")
    public MyLoansPanel(AppContext ctx, Person member, Runnable onReturned) {
        super(new ListTableModel<LoanRecord>(column("Book", String.class, LoanRecord::bookTitle),
                column("Borrowed", Object.class, LoanRecord::borrowDate), column("Due", Object.class, LoanRecord::dueDate),
                column("Returned", Object.class, l -> l.returnDate() == null ? "" : l.returnDate()),
                column("Status", String.class, l -> l.status(LocalDate.now()))));
        this.ctx = ctx;
        this.member = member;
        this.onReturned = onReturned;
        addAction("Return selected book", this::giveBack);
        addAction("Refresh", this::refresh);
        refresh();
    }

    public final void refresh() {
        load(() -> ctx.library.loansOf(member.getId()));
    }

    private void giveBack() {
        requireSelection().ifPresent(l -> Async.run(this, () -> {
            ctx.library.giveBack(l.id(), member.getId());
            return null;
        }, ok -> {
            refresh();
            onReturned.run();
        }));
    }
}
