package com.library.dao.jdbc;

import com.library.dao.LoanDAO;
import com.library.exception.BookNotAvailableException;
import com.library.exception.LibraryException;
import com.library.model.LoanRecord;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class JdbcLoanDAO implements LoanDAO {

    private static final String SELECT =
            "SELECT t.id, t.book_id, b.title AS book_title, t.member_id, u.name AS member_name, "
                    + "t.borrow_date, t.due_date, t.return_date "
                    + "FROM transactions t JOIN books b ON b.id = t.book_id JOIN users u ON u.id = t.member_id";

    private final Database db;

    public JdbcLoanDAO(Database db) {
        this.db = db;
    }

    static LoanRecord map(ResultSet rs) throws SQLException {
        return new LoanRecord(rs.getInt("id"), rs.getInt("book_id"), rs.getString("book_title"),
                rs.getInt("member_id"), rs.getString("member_name"),
                Database.date(rs, "borrow_date"), Database.date(rs, "due_date"), Database.date(rs, "return_date"));
    }

    @Override
    public LoanRecord borrow(int bookId, int memberId, int loanDays, int maxActiveLoans) throws LibraryException {
        try (Connection c = db.get()) {
            c.setAutoCommit(false);
            try {
                LoanRecord loan = borrowInTransaction(c, bookId, memberId, loanDays, maxActiveLoans);
                c.commit();
                return loan;
            } catch (SQLException | LibraryException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw Database.wrap(e);
        }
    }

    private LoanRecord borrowInTransaction(Connection c, int bookId, int memberId, int loanDays, int maxActive)
            throws SQLException, LibraryException {
        // FOR UPDATE locks the book row, so two clients cannot both take the last copy.
        List<int[]> stock = db.query(c, "SELECT available_copies FROM books WHERE id = ? FOR UPDATE",
                rs -> new int[] {rs.getInt(1)}, bookId);
        if (stock.isEmpty()) {
            throw new LibraryException("That book does not exist.");
        }
        List<String> titles = db.query(c, "SELECT title FROM books WHERE id = ?", rs -> rs.getString(1), bookId);
        if (stock.get(0)[0] <= 0) {
            throw new BookNotAvailableException("No copies of '" + titles.get(0) + "' are available right now.");
        }
        List<String> members = db.query(c, "SELECT name FROM users WHERE id = ? AND role = 'MEMBER'",
                rs -> rs.getString(1), memberId);
        if (members.isEmpty()) {
            throw new LibraryException("That member does not exist.");
        }
        int active = db.query(c, "SELECT COUNT(*) FROM transactions WHERE member_id = ? AND return_date IS NULL",
                rs -> rs.getInt(1), memberId).get(0);
        if (active >= maxActive) {
            throw new LibraryException("Borrow limit reached: a member can have at most " + maxActive + " books out.");
        }
        LocalDate today = LocalDate.now();
        LocalDate due = today.plusDays(loanDays);
        int id = db.insert(c, "INSERT INTO transactions (book_id, member_id, borrow_date, due_date) VALUES (?, ?, ?, ?)",
                bookId, memberId, today, due);
        db.update(c, "UPDATE books SET available_copies = available_copies - 1 WHERE id = ?", bookId);
        return new LoanRecord(id, bookId, titles.get(0), memberId, members.get(0), today, due, null);
    }

    @Override
    public void giveBack(int loanId) throws LibraryException {
        try (Connection c = db.get()) {
            c.setAutoCommit(false);
            try {
                List<int[]> loans = db.query(c,
                        "SELECT book_id, CASE WHEN return_date IS NULL THEN 0 ELSE 1 END FROM transactions WHERE id = ? FOR UPDATE",
                        rs -> new int[] {rs.getInt(1), rs.getInt(2)}, loanId);
                if (loans.isEmpty()) {
                    throw new LibraryException("That loan does not exist.");
                }
                if (loans.get(0)[1] == 1) {
                    throw new LibraryException("That book has already been returned.");
                }
                db.update(c, "UPDATE transactions SET return_date = ? WHERE id = ?", LocalDate.now(), loanId);
                db.update(c, "UPDATE books SET available_copies = available_copies + 1 WHERE id = ?", loans.get(0)[0]);
                c.commit();
            } catch (SQLException | LibraryException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw Database.wrap(e);
        }
    }

    @Override
    public List<LoanRecord> findAll() throws LibraryException {
        return db.query(SELECT + " ORDER BY t.id DESC", JdbcLoanDAO::map);
    }

    @Override
    public List<LoanRecord> findByMember(int memberId) throws LibraryException {
        return db.query(SELECT + " WHERE t.member_id = ? ORDER BY t.id DESC", JdbcLoanDAO::map, memberId);
    }

    @Override
    public List<LoanRecord> findActive() throws LibraryException {
        return db.query(SELECT + " WHERE t.return_date IS NULL ORDER BY t.due_date", JdbcLoanDAO::map);
    }

    @Override
    public int countForBook(int bookId) throws LibraryException {
        return db.query("SELECT COUNT(*) FROM transactions WHERE book_id = ?", rs -> rs.getInt(1), bookId).get(0);
    }
}
