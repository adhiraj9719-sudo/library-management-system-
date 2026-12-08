package com.library.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableRowSorter;

/**
 * A resizable table with a toolbar, a debounced quick-filter box, click-to-sort headers and a status
 * line ("Loading...", "12 rows"). All loading happens in the background through {@link Async}.
 */
public class TablePanel<T> extends JPanel {

    private static final long serialVersionUID = 1L;

    private final transient ListTableModel<T> model;
    private final JTable table;
    private final TableRowSorter<ListTableModel<T>> sorter;
    private final JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
    private final JTextField filterField = new JTextField(14);
    private final JLabel status = new JLabel(" ");
    private transient Callable<List<T>> lastLoader;
    private transient Consumer<List<T>> onLoaded = rows -> { };

    public TablePanel(ListTableModel<T> model) {
        super(new BorderLayout());
        this.model = model;
        this.table = new JTable(model);
        this.sorter = new TableRowSorter<>(model);
        table.setRowSorter(sorter);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        // Row height follows the font so the table stays readable on high-DPI screens.
        table.setRowHeight(table.getFontMetrics(table.getFont()).getHeight() + 8);
        table.getTableHeader().setReorderingAllowed(false);

        JPanel top = new JPanel(new BorderLayout());
        JPanel filterBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        filterBox.add(new JLabel("Filter:"));
        filterBox.add(filterField);
        top.add(toolbar, BorderLayout.CENTER);
        top.add(filterBox, BorderLayout.EAST);
        status.setBorder(BorderFactory.createEmptyBorder(2, 8, 4, 8));

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);

        Debouncer debounce = new Debouncer(250, this::applyFilter);
        filterField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { debounce.trigger(); }
            @Override public void removeUpdate(DocumentEvent e) { debounce.trigger(); }
            @Override public void changedUpdate(DocumentEvent e) { debounce.trigger(); }
        });
    }

    public JButton addAction(String text, Runnable action) {
        JButton b = new JButton(text);
        b.addActionListener(e -> action.run());
        toolbar.add(b);
        return b;
    }

    public void onLoaded(Consumer<List<T>> callback) {
        this.onLoaded = callback;
    }

    /** Loads rows in the background; the table keeps its old rows until the new ones arrive. */
    public void load(Callable<List<T>> loader) {
        this.lastLoader = loader;
        status.setText("Loading...");
        Async.runWithErrors(this, loader, rows -> {
            model.setRows(rows);
            status.setText(rows.size() + (rows.size() == 1 ? " row" : " rows"));
            onLoaded.accept(rows);
        }, e -> {
            status.setText("Could not load. Use Refresh to try again.");
            Ui.showError(this, e);
        });
    }

    public void reload() {
        if (lastLoader != null) {
            load(lastLoader);
        }
    }

    public Optional<T> selected() {
        int viewRow = table.getSelectedRow();
        return viewRow < 0 ? Optional.empty() : Optional.of(model.rowAt(table.convertRowIndexToModel(viewRow)));
    }

    /** Selected row, or a "select a row first" message and empty. */
    public Optional<T> requireSelection() {
        Optional<T> s = selected();
        if (s.isEmpty()) {
            Ui.info(this, "Select a row in the table first.");
        }
        return s;
    }

    public JTable table() {
        return table;
    }

    private void applyFilter() {
        String text = filterField.getText().trim();
        sorter.setRowFilter(text.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(text)));
    }
}
