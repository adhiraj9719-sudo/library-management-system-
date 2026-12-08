package com.library.dao.jdbc;

import com.library.exception.LibraryException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Small JDBC helper. Every query is a {@link PreparedStatement} (so user input is never concatenated
 * into SQL) and every resource is closed by try-with-resources.
 */
public final class Database {

    private final String url;
    private final String user;
    private final String password;

    public Database(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    public Connection get() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    public <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) throws LibraryException {
        try (Connection c = get()) {
            return query(c, sql, mapper, params);
        } catch (SQLException e) {
            throw wrap(e);
        }
    }

    /** Runs a query on an existing connection, for work that must share one transaction. */
    public <T> List<T> query(Connection c, String sql, RowMapper<T> mapper, Object... params) throws SQLException {
        List<T> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(mapper.map(rs));
                }
            }
        }
        return out;
    }

    public <T> Optional<T> queryOne(String sql, RowMapper<T> mapper, Object... params) throws LibraryException {
        return query(sql, mapper, params).stream().findFirst();
    }

    public int update(String sql, Object... params) throws LibraryException {
        try (Connection c = get()) {
            return update(c, sql, params);
        } catch (SQLException e) {
            throw wrap(e);
        }
    }

    public int update(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        }
    }

    /** Runs an INSERT and returns the generated key. */
    public int insert(String sql, Object... params) throws LibraryException {
        try (Connection c = get()) {
            return insert(c, sql, params);
        } catch (SQLException e) {
            throw wrap(e);
        }
    }

    public int insert(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, params);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public static LibraryException wrap(SQLException e) {
        String state = e.getSQLState();
        if (state != null && state.startsWith("23")) {
            return new LibraryException("That change was refused because it duplicates or conflicts with existing data.", e);
        }
        return new LibraryException("Database error: " + e.getMessage(), e);
    }

    private static void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            if (p instanceof LocalDate d) {
                ps.setObject(i + 1, java.sql.Date.valueOf(d));
            } else if (p instanceof LocalDateTime t) {
                ps.setObject(i + 1, Timestamp.valueOf(t));
            } else {
                ps.setObject(i + 1, p);
            }
        }
    }

    static LocalDate date(ResultSet rs, String column) throws SQLException {
        java.sql.Date d = rs.getDate(column);
        return d == null ? null : d.toLocalDate();
    }
}
