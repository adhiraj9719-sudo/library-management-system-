package com.library.support;

import com.library.dao.BookDAO;
import com.library.dao.LoanDAO;
import com.library.dao.NotificationDAO;
import com.library.dao.UserDAO;
import com.library.exception.BookNotAvailableException;
import com.library.exception.LibraryException;
import com.library.model.Book;
import com.library.model.LoanRecord;
import com.library.model.Member;
import com.library.model.Notification;
import com.library.model.Person;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory stand-ins for the DAO interfaces, so the service classes can be unit-tested in
 * milliseconds without a database. The JDBC implementations are covered by JdbcIntegrationTest.
 */
public final class FakeDaos {

    public final Books books = new Books();
    public final Users users = new Users();
    public final Loans loans = new Loans(books, users);
    public final Notifications notifications = new Notifications();

    public static final class Books implements BookDAO {
        final Map<Integer, Book> rows = new LinkedHashMap<>();
        private final AtomicInteger ids = new AtomicInteger();

        @Override public int add(Book b) {
            int id = ids.incrementAndGet();
            rows.put(id, b.withId(id));
            return id;
        }
        @Override public void update(Book b) { rows.put(b.id(), b); }
        @Override public void delete(int id) { rows.remove(id); }
        @Override public Optional<Book> findById(int id) { return Optional.ofNullable(rows.get(id)); }
        @Override public List<Book> findAll() { return new ArrayList<>(rows.values()); }
        @Override public List<Book> search(String field, String keyword) {
            String k = keyword.toLowerCase();
            return rows.values().stream().filter(b -> switch (field) {
                case "author" -> b.author().toLowerCase().contains(k);
                case "genre" -> b.genre().toLowerCase().contains(k);
                default -> b.title().toLowerCase().contains(k);
            }).toList();
        }
    }

    public static final class Users implements UserDAO {
        final Map<Integer, Person> rows = new LinkedHashMap<>();
        private final AtomicInteger ids = new AtomicInteger();

        @Override public int add(Person p) {
            int id = ids.incrementAndGet();
            p.setId(id);
            rows.put(id, p);
            return id;
        }
        @Override public void update(Person p) { rows.put(p.getId(), p); }
        @Override public void delete(int id) { rows.remove(id); }
        @Override public Optional<Person> findById(int id) { return Optional.ofNullable(rows.get(id)); }
        @Override public List<Person> findAll() { return new ArrayList<>(rows.values()); }
        @Override public Optional<Person> findByEmail(String email) {
            return rows.values().stream().filter(p -> p.getEmail().equalsIgnoreCase(email)).findFirst();
        }
        @Override public List<Person> findMembers() {
            return rows.values().stream().filter(p -> Person.ROLE_MEMBER.equals(p.getRole())).toList();
        }
        @Override public boolean existsLibrarian() {
            return rows.values().stream().anyMatch(p -> Person.ROLE_LIBRARIAN.equals(p.getRole()));
        }
        @Override public void updatePasswordHash(int userId, String hash) { rows.get(userId).setPasswordHash(hash); }

        /** Adds a member with a ready-made hash, e.g. a legacy SHA-256 one. */
        public Member addMemberWithHash(String name, String email, String hash) {
            Member m = new Member(0, name, email, hash);
            add(m);
            return m;
        }
    }

    public static final class Loans implements LoanDAO {
        final List<LoanRecord> rows = new ArrayList<>();
        private final AtomicInteger ids = new AtomicInteger();
        private final Books books;
        private final Users users;

        Loans(Books books, Users users) {
            this.books = books;
            this.users = users;
        }

        @Override public synchronized LoanRecord borrow(int bookId, int memberId, int days, int max) throws LibraryException {
            Book b = books.rows.get(bookId);
            if (b == null) throw new LibraryException("That book does not exist.");
            if (!b.isAvailable()) throw new BookNotAvailableException("No copies available.");
            Person m = users.rows.get(memberId);
            if (m == null) throw new LibraryException("That member does not exist.");
            if (findByMember(memberId).stream().filter(LoanRecord::isActive).count() >= max) {
                throw new LibraryException("Borrow limit reached.");
            }
            books.rows.put(bookId, new Book(b.id(), b.title(), b.author(), b.genre(), b.totalCopies(), b.availableCopies() - 1));
            LoanRecord loan = new LoanRecord(ids.incrementAndGet(), bookId, b.title(), memberId, m.getName(),
                    LocalDate.now(), LocalDate.now().plusDays(days), null);
            rows.add(loan);
            return loan;
        }

        @Override public synchronized void giveBack(int loanId) throws LibraryException {
            for (int i = 0; i < rows.size(); i++) {
                LoanRecord l = rows.get(i);
                if (l.id() == loanId) {
                    if (!l.isActive()) throw new LibraryException("That book has already been returned.");
                    rows.set(i, new LoanRecord(l.id(), l.bookId(), l.bookTitle(), l.memberId(), l.memberName(),
                            l.borrowDate(), l.dueDate(), LocalDate.now()));
                    Book b = books.rows.get(l.bookId());
                    books.rows.put(b.id(), new Book(b.id(), b.title(), b.author(), b.genre(), b.totalCopies(), b.availableCopies() + 1));
                    return;
                }
            }
            throw new LibraryException("That loan does not exist.");
        }

        /** Test helper: insert a loan with exact dates (e.g. an overdue one). */
        public LoanRecord addRaw(int bookId, int memberId, LocalDate borrowed, LocalDate due, LocalDate returned) {
            Book b = books.rows.get(bookId);
            LoanRecord loan = new LoanRecord(ids.incrementAndGet(), bookId, b.title(), memberId,
                    users.rows.get(memberId).getName(), borrowed, due, returned);
            rows.add(loan);
            return loan;
        }

        @Override public List<LoanRecord> findAll() { return new ArrayList<>(rows); }
        @Override public List<LoanRecord> findByMember(int memberId) {
            return rows.stream().filter(l -> l.memberId() == memberId).toList();
        }
        @Override public List<LoanRecord> findActive() { return rows.stream().filter(LoanRecord::isActive).toList(); }
        @Override public int countForBook(int bookId) { return (int) rows.stream().filter(l -> l.bookId() == bookId).count(); }
    }

    public static final class Notifications implements NotificationDAO {
        public final List<Notification> rows = new ArrayList<>();
        private final AtomicInteger ids = new AtomicInteger();

        @Override public void add(int memberId, String message) {
            rows.add(new Notification(ids.incrementAndGet(), memberId, message, LocalDateTime.now(), false));
        }
        @Override public List<Notification> findByMember(int memberId) {
            return rows.stream().filter(n -> n.memberId() == memberId).toList();
        }
        @Override public int countUnread(int memberId) {
            return (int) rows.stream().filter(n -> n.memberId() == memberId && !n.read()).count();
        }
        @Override public void markAllRead(int memberId) {
            rows.replaceAll(n -> n.memberId() == memberId
                    ? new Notification(n.id(), n.memberId(), n.message(), n.createdAt(), true) : n);
        }
        @Override public boolean exists(int memberId, String message) {
            return rows.stream().anyMatch(n -> n.memberId() == memberId && n.message().equals(message));
        }
    }
}
