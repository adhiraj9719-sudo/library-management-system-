package com.library.ui;

import java.util.List;
import java.util.function.Function;
import javax.swing.table.AbstractTableModel;

/** A read-only table model driven by column definitions, reusable for every entity type. */
public class ListTableModel<T> extends AbstractTableModel {

    private static final long serialVersionUID = 1L;

    /** One column: heading, value type (for correct sorting) and how to read the value from a row. */
    public record Column<T>(String name, Class<?> type, Function<T, Object> value) {
    }

    public static <T> Column<T> column(String name, Class<?> type, Function<T, Object> value) {
        return new Column<>(name, type, value);
    }

    private final transient List<Column<T>> columns;
    private transient List<T> rows = List.of();

    @SafeVarargs
    public ListTableModel(Column<T>... columns) {
        this.columns = List.of(columns);
    }

    public void setRows(List<T> newRows) {
        this.rows = List.copyOf(newRows);
        fireTableDataChanged();
    }

    public T rowAt(int modelRow) {
        return rows.get(modelRow);
    }

    @Override public int getRowCount() { return rows.size(); }
    @Override public int getColumnCount() { return columns.size(); }
    @Override public String getColumnName(int c) { return columns.get(c).name(); }
    @Override public Class<?> getColumnClass(int c) { return columns.get(c).type(); }
    @Override public Object getValueAt(int r, int c) { return columns.get(c).value().apply(rows.get(r)); }
}
