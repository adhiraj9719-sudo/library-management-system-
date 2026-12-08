package com.library.ui;

import com.library.AppContext;
import com.library.model.Book;
import com.library.model.Person;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import static com.library.ui.ListTableModel.column;

/** Member tab: search the catalogue as you type, then borrow the selected book. */
public class CatalogPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private final transient AppContext ctx;
    private final transient Person member;
    private final transient Runnable onLoanChanged;
    private final JComboBox<String> field = new JComboBox<>(new String[] {"title", "author", "genre"});
    private final JTextField query = new JTextField(22);
    private final TablePanel<Book> table;

    @SuppressWarnings("unchecked")
    public CatalogPanel(AppContext ctx, Person member, Runnable onLoanChanged) {
        super(new BorderLayout());
        this.ctx = ctx;
        this.member = member;
        this.onLoanChanged = onLoanChanged;
        table = new TablePanel<>(new ListTableModel<Book>(column("Title", String.class, Book::title),
                column("Author", String.class, Book::author), column("Genre", String.class, Book::genre),
                column("Available", Integer.class, Book::availableCopies)));
        table.addAction("Borrow selected book", this::borrow);

        JPanel search = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        search.add(new JLabel("Search by"));
        search.add(field);
        search.add(query);
        JButton go = new JButton("Search");
        search.add(go);
        add(search, BorderLayout.NORTH);
        add(table, BorderLayout.CENTER);

        go.addActionListener(e -> search());
        field.addActionListener(e -> search());
        Debouncer typing = new Debouncer(300, this::search);   // search while typing, once the user pauses
        query.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { typing.trigger(); }
            @Override public void removeUpdate(DocumentEvent e) { typing.trigger(); }
            @Override public void changedUpdate(DocumentEvent e) { typing.trigger(); }
        });
        search();
    }

    public final void search() {
        // Read the Swing components here on the EDT; the background loader only sees plain strings.
        String f = String.valueOf(field.getSelectedItem());
        String q = query.getText();
        table.load(() -> ctx.library.searchBooks(f, q));
    }

    private void borrow() {
        table.requireSelection().ifPresent(book -> Async.run(this,
                () -> ctx.library.borrow(member.getId(), book.id()),
                loan -> {
                    Ui.info(this, "Borrowed '" + loan.bookTitle() + "'. Please return it by " + loan.dueDate() + ".");
                    search();
                    onLoanChanged.run();
                }));
    }
}
