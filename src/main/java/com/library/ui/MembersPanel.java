package com.library.ui;

import com.library.AppContext;
import com.library.model.Person;
import static com.library.ui.ListTableModel.column;

/** Librarian tab: create and delete member accounts. */
public class MembersPanel extends TablePanel<Person> {

    private static final long serialVersionUID = 1L;
    private final transient AppContext ctx;

    @SuppressWarnings("unchecked")
    public MembersPanel(AppContext ctx) {
        super(new ListTableModel<Person>(column("ID", Integer.class, Person::getId),
                column("Name", String.class, Person::getName), column("Email", String.class, Person::getEmail)));
        this.ctx = ctx;
        addAction("Add member", this::add);
        addAction("Delete member", this::delete);
        addAction("Refresh", this::refresh);
        refresh();
    }

    public final void refresh() {
        load(ctx.library::listMembers);
    }

    private void add() {
        String[] v = Ui.form(this, "Add member", new String[] {"Name", "Email", "Password"}, new String[] {"", "", ""}, 2);
        if (v != null) {
            Async.run(this, () -> ctx.auth.registerMember(v[0], v[1], v[2]), member -> refresh());
        }
    }

    private void delete() {
        requireSelection().ifPresent(m -> {
            if (Ui.confirm(this, "Delete member '" + m.getName() + "' and their history?")) {
                Async.run(this, () -> {
                    ctx.library.deleteMember(m.getId());
                    return null;
                }, ok -> refresh());
            }
        });
    }
}
