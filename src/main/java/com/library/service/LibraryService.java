package com.library.service;

import com.library.dao.BookDAO;
import com.library.dao.LoanDAO;
import com.library.dao.NotificationDAO;
import com.library.dao.UserDAO;
import com.library.exception.LibraryException;
import com.library.exception.ValidationException;
import com.library.model.Book;
import com.library.model.LoanRecord;
import com.library.model.Person;
import com.library.util.Csv;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Catalogue, loans and reports. The business rules live here so the GUI and the servlets share them. */
public class LibraryService {

    /** Snapshot of the inventory for the dashboards and the CSV export. */
    public record Report(int titles, int copies, int available, int activeLoans, int overdue,
                         Map<String, Long> titlesPerGenre, List<Book> outOfStock, Map<String, Long> topBorrowed) {
    }

    private final BookDAO books;
    private final UserDAO users;
    private final LoanDAO loans;
    private final NotificationDAO notifications;
    private final int loanDays;
    private final int maxActiveLoans;
    /** One shared lock: borrow and return never run at the same time inside this application. */
    private final Object loanLock = new Object();

    public LibraryService(BookDAO books, UserDAO users, LoanDAO loans, NotificationDAO notifications,
                          int loanDays, int maxActiveLoans) {
        this.books = books;
        this.users = users;
        this.loans = loans;
        this.notifications = notifications;
        this.loanDays = loanDays;
        this.maxActiveLoans = maxActiveLoans;
    }

    // ---- books ---------------------------------------------------------------------------

    public List<Book> listBooks() throws LibraryException {
        return books.findAll();
    }

    public List<Book> searchBooks(String field, String keyword) throws LibraryException {
        return keyword == null || keyword.isBlank() ? books.findAll() : books.search(field, keyword.trim());
    }

    public Book addBook(String title, String author, String genre, int copies) throws LibraryException {
        Book draft = validated(0, title, author, genre, copies, copies);
        return draft.withId(books.add(draft));
    }

    /** Changing the total also moves the available count by the same amount, never below zero. */
    public void updateBook(int id, String title, String author, String genre, int totalCopies) throws LibraryException {
        Book existing = books.findById(id).orElseThrow(() -> new LibraryException("That book does not exist."));
        int onLoan = existing.totalCopies() - existing.availableCopies();
        if (totalCopies < onLoan) {
            throw new ValidationException("Total copies cannot be below the " + onLoan + " copies currently on loan.");
        }
        books.update(validated(id, title, author, genre, totalCopies, totalCopies - onLoan));
    }

    public void deleteBook(int id) throws LibraryException {
        if (loans.countForBook(id) > 0) {
            throw new ValidationException("This book has borrowing history and cannot be deleted.");
        }
        books.delete(id);
    }

    private static Book validated(int id, String title, String author, String genre, int total, int available)
            throws ValidationException {
        String t = title == null ? "" : title.trim();
        String a = author == null ? "" : author.trim();
        String g = genre == null ? "" : genre.trim();
        if (t.isEmpty() || a.isEmpty() || g.isEmpty()) {
            throw new ValidationException("Title, author and genre are required.");
        }
        if (t.length() > 200 || a.length() > 150 || g.length() > 60) {
            throw new ValidationException("Title, author or genre is too long.");
        }
        if (total < 0 || total > 10_000) {
            throw new ValidationException("Copies must be between 0 and 10000.");
        }
        return new Book(id, t, a, g, total, available);
    }

    // ---- members -------------------------------------------------------------------------

    public List<Person> listMembers() throws LibraryException {
        return users.findMembers();
    }

    public void deleteMember(int id) throws LibraryException {
        boolean isMember = users.findMembers().stream().anyMatch(m -> m.getId() == id);
        if (!isMember) {
            throw new ValidationException("That member does not exist.");
        }
        if (loans.findByMember(id).stream().anyMatch(LoanRecord::isActive)) {
            throw new ValidationException("This member still has books on loan.");
        }
        users.delete(id);
    }

    // ---- loans ---------------------------------------------------------------------------

    public LoanRecord borrow(int memberId, int bookId) throws LibraryException {
        LoanRecord loan;
        synchronized (loanLock) {
            loan = loans.borrow(bookId, memberId, loanDays, maxActiveLoans);
        }
        notifyQuietly(memberId, "You borrowed '" + loan.bookTitle() + "'. Please return it by " + loan.dueDate() + ".");
        return loan;
    }

    /** @param requesterId the member returning it, or null when a librarian does it for anyone */
    public void giveBack(int loanId, Integer requesterId) throws LibraryException {
        if (requesterId != null) {
            boolean theirs = loans.findByMember(requesterId).stream().anyMatch(l -> l.id() == loanId);
            if (!theirs) {
                throw new ValidationException("That loan is not yours.");
            }
        }
        synchronized (loanLock) {
            loans.giveBack(loanId);
        }
    }

    public List<LoanRecord> allLoans() throws LibraryException {
        return loans.findAll();
    }

    public List<LoanRecord> loansOf(int memberId) throws LibraryException {
        return loans.findByMember(memberId);
    }

    private void notifyQuietly(int memberId, String message) {
        try {
            notifications.add(memberId, message);
        } catch (LibraryException e) {
            // The loan is already saved; a missing alert must not undo it.
        }
    }

    // ---- reports -------------------------------------------------------------------------

    public Report report() throws LibraryException {
        List<Book> all = books.findAll();
        List<LoanRecord> every = loans.findAll();
        LocalDate today = LocalDate.now();
        Map<String, Long> perGenre = all.stream()
                .collect(Collectors.groupingBy(Book::genre, TreeMap::new, Collectors.counting()));
        Map<String, Long> top = every.stream()
                .collect(Collectors.groupingBy(LoanRecord::bookTitle, Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(5)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
        return new Report(all.size(),
                all.stream().mapToInt(Book::totalCopies).sum(),
                all.stream().mapToInt(Book::availableCopies).sum(),
                (int) every.stream().filter(LoanRecord::isActive).count(),
                (int) every.stream().filter(l -> l.isOverdue(today)).count(),
                perGenre,
                all.stream().filter(b -> !b.isAvailable()).collect(Collectors.toList()),
                top);
    }

    public String inventoryCsv() throws LibraryException {
        StringBuilder sb = new StringBuilder(Csv.row(List.of("ID", "Title", "Author", "Genre", "Total", "Available")));
        for (Book b : books.findAll()) {
            sb.append(Csv.row(List.of(b.id(), b.title(), b.author(), b.genre(), b.totalCopies(), b.availableCopies())));
        }
        return sb.toString();
    }

    /** Helper for callers that need a lookup table of books by id. */
    public Map<Integer, Book> booksById() throws LibraryException {
        return books.findAll().stream().collect(Collectors.toMap(Book::id, Function.identity(), (a, b) -> a, LinkedHashMap::new));
    }

    public List<String> genres() throws LibraryException {
        return new ArrayList<>(report().titlesPerGenre().keySet());
    }
}
