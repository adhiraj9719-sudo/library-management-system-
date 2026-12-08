package com.library.dao.jdbc;

import com.library.dao.BookDAO;
import com.library.exception.LibraryException;
import com.library.model.Book;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class JdbcBookDAO implements BookDAO {

    private static final String SELECT =
            "SELECT id, title, author, genre, total_copies, available_copies FROM books";

    private final Database db;

    public JdbcBookDAO(Database db) {
        this.db = db;
    }

    static Book map(ResultSet rs) throws SQLException {
        return new Book(rs.getInt("id"), rs.getString("title"), rs.getString("author"), rs.getString("genre"),
                rs.getInt("total_copies"), rs.getInt("available_copies"));
    }

    @Override
    public int add(Book b) throws LibraryException {
        return db.insert("INSERT INTO books (title, author, genre, total_copies, available_copies) VALUES (?, ?, ?, ?, ?)",
                b.title(), b.author(), b.genre(), b.totalCopies(), b.availableCopies());
    }

    @Override
    public void update(Book b) throws LibraryException {
        db.update("UPDATE books SET title = ?, author = ?, genre = ?, total_copies = ?, available_copies = ? WHERE id = ?",
                b.title(), b.author(), b.genre(), b.totalCopies(), b.availableCopies(), b.id());
    }

    @Override
    public void delete(int id) throws LibraryException {
        db.update("DELETE FROM books WHERE id = ?", id);
    }

    @Override
    public Optional<Book> findById(int id) throws LibraryException {
        return db.queryOne(SELECT + " WHERE id = ?", JdbcBookDAO::map, id);
    }

    @Override
    public List<Book> findAll() throws LibraryException {
        return db.query(SELECT + " ORDER BY title", JdbcBookDAO::map);
    }

    @Override
    public List<Book> search(String field, String keyword) throws LibraryException {
        // The column name cannot be a bind parameter, so it comes from a fixed whitelist.
        String column = switch (field == null ? "" : field.toLowerCase()) {
            case "author" -> "author";
            case "genre" -> "genre";
            default -> "title";
        };
        // Backslash is LIKE's default escape character in MySQL and H2: treat %, _ and \ in the input literally.
        String literal = (keyword == null ? "" : keyword).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return db.query(SELECT + " WHERE LOWER(" + column + ") LIKE ? ORDER BY title",
                JdbcBookDAO::map, "%" + literal.toLowerCase() + "%");
    }
}
