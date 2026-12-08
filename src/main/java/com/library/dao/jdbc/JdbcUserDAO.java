package com.library.dao.jdbc;

import com.library.dao.UserDAO;
import com.library.exception.LibraryException;
import com.library.model.Librarian;
import com.library.model.Member;
import com.library.model.Person;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class JdbcUserDAO implements UserDAO {

    private static final String SELECT = "SELECT id, name, email, password_hash, role FROM users";

    private final Database db;

    public JdbcUserDAO(Database db) {
        this.db = db;
    }

    static Person map(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String name = rs.getString("name");
        String email = rs.getString("email");
        String hash = rs.getString("password_hash");
        return Person.ROLE_LIBRARIAN.equals(rs.getString("role"))
                ? new Librarian(id, name, email, hash)
                : new Member(id, name, email, hash);
    }

    @Override
    public int add(Person p) throws LibraryException {
        return db.insert("INSERT INTO users (name, email, password_hash, role) VALUES (?, ?, ?, ?)",
                p.getName(), p.getEmail(), p.getPasswordHash(), p.getRole());
    }

    @Override
    public void update(Person p) throws LibraryException {
        db.update("UPDATE users SET name = ?, email = ? WHERE id = ?", p.getName(), p.getEmail(), p.getId());
    }

    @Override
    public void delete(int id) throws LibraryException {
        db.update("DELETE FROM users WHERE id = ?", id);
    }

    @Override
    public Optional<Person> findById(int id) throws LibraryException {
        return db.queryOne(SELECT + " WHERE id = ?", JdbcUserDAO::map, id);
    }

    @Override
    public List<Person> findAll() throws LibraryException {
        return db.query(SELECT + " ORDER BY name", JdbcUserDAO::map);
    }

    @Override
    public Optional<Person> findByEmail(String email) throws LibraryException {
        return db.queryOne(SELECT + " WHERE LOWER(email) = LOWER(?)", JdbcUserDAO::map, email);
    }

    @Override
    public List<Person> findMembers() throws LibraryException {
        return db.query(SELECT + " WHERE role = ? ORDER BY name", JdbcUserDAO::map, Person.ROLE_MEMBER);
    }

    @Override
    public boolean existsLibrarian() throws LibraryException {
        return !db.query("SELECT id FROM users WHERE role = ?", rs -> rs.getInt("id"), Person.ROLE_LIBRARIAN).isEmpty();
    }

    @Override
    public void updatePasswordHash(int userId, String passwordHash) throws LibraryException {
        db.update("UPDATE users SET password_hash = ? WHERE id = ?", passwordHash, userId);
    }
}
