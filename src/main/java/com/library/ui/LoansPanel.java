package com.library.ui;

import com.library.AppContext;
import com.library.model.LoanRecord;
import java.time.LocalDate;
import static com.library.ui.ListTableModel.column;

/** Librarian tab: every loan, issue a book to a member, record a return. */
public class LoansPanel extends TablePanel<LoanRecord> {

    private static final long serialVersionUID = 1L;
    private final transient AppContext ctx;

    @SuppressWarnings("unchecked")
    public LoansPanel(AppContext ctx) {
        super(new ListTableModel<LoanRecord>(column("ID", Integer.class, LoanRecord::id),
                column("Book", String.class, LoanRecord::bookTitle), column("Member", String.class, LoanRecord::memberName),
                column("Borrowed", Object.class, LoanRecord::borrowDate), column("Due", Object.class, LoanRecord::dueDate),
                column("Returned", Object.class, l -> l.returnDate() == null ? "" : l.returnDate()),
                column("Status", String.class, l -> l.status(LocalDate.now()))));
        this.ctx = ctx;
        addAction("Issue book", this::issue);
        addAction("Return selected", this::giveBack);
        addAction("Refresh", this::refresh);
        refresh();
    }

    public final void refresh() {
        load(ctx.library::allLoans);
    }

    private void issue() {
        String[] v = Ui.form(this, "Issue book", new String[] {"Book ID", "Member ID"}, new String[] {"", ""});
        if (v != null) {
            Async.run(this, () -> ctx.library.borrow(Ui.parseInt(v[1], "Member ID"), Ui.parseInt(v[0], "Book ID")),
                    loan -> {
                        Ui.info(this, "Issued '" + loan.bookTitle() + "' to " + loan.memberName() + ". Due " + loan.dueDate() + ".");
                        refresh();
                    });
        }
    }

    private void giveBack() {
        requireSelection().ifPresent(l -> Async.run(this, () -> {
            ctx.library.giveBack(l.id(), null);
            return null;
        }, ok -> refresh()));
    }
}
