package com.library.ui;

import com.library.AppContext;
import com.library.model.Book;
import static com.library.ui.ListTableModel.column;

/** Librarian tab: add, edit and delete books. */
public class BooksPanel extends TablePanel<Book> {

    private static final long serialVersionUID = 1L;
    private static final String[] LABELS = {"Title", "Author", "Genre", "Total copies"};
    private final transient AppContext ctx;

    @SuppressWarnings("unchecked")
    public BooksPanel(AppContext ctx) {
        super(new ListTableModel<Book>(
                column("ID", Integer.class, Book::id), column("Title", String.class, Book::title),
                column("Author", String.class, Book::author), column("Genre", String.class, Book::genre),
                column("Total", Integer.class, Book::totalCopies), column("Available", Integer.class, Book::availableCopies)));
        this.ctx = ctx;
        addAction("Add book", this::add);
        addAction("Edit book", this::edit);
        addAction("Delete book", this::delete);
        addAction("Refresh", this::refresh);
        refresh();
    }

    public final void refresh() {
        load(ctx.library::listBooks);
    }

    private void add() {
        String[] v = Ui.form(this, "Add book", LABELS, new String[] {"", "", "", "1"});
        if (v != null) {
            Async.run(this, () -> {
                ctx.library.addBook(v[0], v[1], v[2], Ui.parseInt(v[3], "Total copies"));
                return null;
            }, ok -> refresh());
        }
    }

    private void edit() {
        requireSelection().ifPresent(b -> {
            String[] v = Ui.form(this, "Edit book", LABELS,
                    new String[] {b.title(), b.author(), b.genre(), String.valueOf(b.totalCopies())});
            if (v != null) {
                Async.run(this, () -> {
                    ctx.library.updateBook(b.id(), v[0], v[1], v[2], Ui.parseInt(v[3], "Total copies"));
                    return null;
                }, ok -> refresh());
            }
        });
    }

    private void delete() {
        requireSelection().ifPresent(b -> {
            if (Ui.confirm(this, "Delete '" + b.title() + "'?")) {
                Async.run(this, () -> {
                    ctx.library.deleteBook(b.id());
                    return null;
                }, ok -> refresh());
            }
        });
    }
}
