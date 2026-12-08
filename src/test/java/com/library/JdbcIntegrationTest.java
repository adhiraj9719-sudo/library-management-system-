package com.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.library.dao.jdbc.SchemaLoader;
import com.library.exception.BookNotAvailableException;
import com.library.exception.LibraryException;
import com.library.model.Book;
import com.library.model.LoanRecord;
import com.library.model.Member;
import com.library.support.TestApp;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The real JDBC classes against a real (in-memory H2) database: SQL, transactions, constraints. */
class JdbcIntegrationTest {

    private AppContext ctx;
    private Member ann;

    @BeforeEach
    void setUp() throws LibraryException {
        ctx = TestApp.create();
        ann = ctx.auth.registerMember("Ann Lee", "ann@example.com", TestApp.STRONG);
    }

    private Book addBook(String title, int copies) throws LibraryException {
        return ctx.library.addBook(title, "Author", "Genre", copies);
    }

    private int available(Book b) throws LibraryException {
        return ctx.books.findById(b.id()).orElseThrow().availableCopies();
    }

    @Test
    void theSchemaCanBeAppliedRepeatedly() throws LibraryException {
        SchemaLoader.apply(ctx.database);
        SchemaLoader.apply(ctx.database);
        assertTrue(ctx.users.existsLibrarian());
    }

    @Test
    void borrowAndReturnMoveTheStockAndTheLoanStatus() throws LibraryException {
        Book b = addBook("Dune", 2);
        LoanRecord loan = ctx.library.borrow(ann.getId(), b.id());
        assertEquals(1, available(b));
        assertTrue(ctx.loans.findActive().stream().anyMatch(l -> l.id() == loan.id()));
        ctx.library.giveBack(loan.id(), ann.getId());
        assertEquals(2, available(b));
        assertTrue(ctx.loans.findActive().isEmpty());
        assertEquals("Returned", ctx.loans.findByMember(ann.getId()).get(0).status(java.time.LocalDate.now()));
    }

    @Test
    void theLastCopyCannotBeBorrowedTwice() throws LibraryException {
        Book b = addBook("Rare", 1);
        Member bob = ctx.auth.registerMember("Bob Ray", "bob@example.com", TestApp.STRONG);
        ctx.library.borrow(ann.getId(), b.id());
        assertThrows(BookNotAvailableException.class, () -> ctx.library.borrow(bob.getId(), b.id()));
        assertEquals(0, available(b));
    }

    @Test
    void theLoanLimitIsEnforcedAndAFailedBorrowChangesNothing() throws LibraryException {
        Book a = addBook("A", 3);
        Book b = addBook("B", 3);
        Book c = addBook("C", 3);
        ctx.library.borrow(ann.getId(), a.id());
        ctx.library.borrow(ann.getId(), b.id());              // the test configuration allows 2 at once
        LibraryException e = assertThrows(LibraryException.class, () -> ctx.library.borrow(ann.getId(), c.id()));
        assertTrue(e.getMessage().contains("limit"), e.getMessage());
        assertEquals(3, available(c), "the rejected borrow must be rolled back");
        assertEquals(2, ctx.loans.findByMember(ann.getId()).size());
    }

    @Test
    void unknownBooksMembersAndDoubleReturnsAreRefused() throws LibraryException {
        Book b = addBook("Dune", 1);
        assertThrows(LibraryException.class, () -> ctx.library.borrow(ann.getId(), 9999));
        assertThrows(LibraryException.class, () -> ctx.library.borrow(9999, b.id()));
        assertEquals(1, available(b));
        LoanRecord loan = ctx.library.borrow(ann.getId(), b.id());
        ctx.library.giveBack(loan.id(), null);
        assertThrows(LibraryException.class, () -> ctx.library.giveBack(loan.id(), null));
        assertEquals(1, available(b), "a second return must not add a phantom copy");
    }

    @Test
    void manyThreadsRacingForOneCopyProduceExactlyOneLoan() throws Exception {
        Book b = addBook("Contested", 1);
        List<Member> members = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            members.add(ctx.auth.registerMember("Racer " + i, "racer" + i + "@example.com", TestApp.STRONG));
        }
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<Boolean>> results = new ArrayList<>();
            for (Member m : members) {
                Callable<Boolean> task = () -> {
                    try {
                        ctx.library.borrow(m.getId(), b.id());
                        return true;
                    } catch (BookNotAvailableException e) {
                        return false;
                    }
                };
                results.add(pool.submit(task));
            }
            int winners = 0;
            for (Future<Boolean> f : results) {
                winners += f.get(30, TimeUnit.SECONDS) ? 1 : 0;
            }
            assertEquals(1, winners);
            assertEquals(0, available(b));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void searchTreatsWildcardCharactersLiterally() throws LibraryException {
        addBook("100% Pure", 1);
        addBook("Plain Title", 1);
        addBook("Under_score", 1);
        assertEquals(1, ctx.books.search("title", "100%").size());
        assertEquals(1, ctx.books.search("title", "_score").size());
        assertEquals(0, ctx.books.search("title", "%'; DROP TABLE books; --").size());
        assertEquals(3, ctx.books.findAll().size(), "the table must still be intact");
        assertEquals(1, ctx.books.search("title", "T").size());   // only "Plain Title" contains a t
        assertEquals(1, ctx.books.search("nonsense-field", "plain").size(), "unknown fields fall back to title");
    }

    @Test
    void theDatabaseItselfProtectsBooksWithHistoryAndDuplicateEmails() throws LibraryException {
        Book b = addBook("Dune", 1);
        ctx.library.borrow(ann.getId(), b.id());
        assertThrows(LibraryException.class, () -> ctx.books.delete(b.id()), "foreign key must restrict");
        assertThrows(LibraryException.class,
                () -> ctx.users.add(new Member(0, "Clone", "ANN@example.com".toLowerCase(), "x")), "unique email");
    }

    @Test
    void deletingAMemberCascadesToTheirLoansAndAlerts() throws LibraryException {
        Book b = addBook("Dune", 2);
        LoanRecord loan = ctx.library.borrow(ann.getId(), b.id());
        ctx.library.giveBack(loan.id(), null);
        assertFalse(ctx.notifications.findByMember(ann.getId()).isEmpty());
        ctx.library.deleteMember(ann.getId());
        assertTrue(ctx.loans.findAll().isEmpty());
        assertTrue(ctx.notifications.findByMember(ann.getId()).isEmpty());
    }

    @Test
    void notificationsTrackReadState() throws LibraryException {
        ctx.notifications.add(ann.getId(), "Hello");
        ctx.notifications.add(ann.getId(), "World");
        assertEquals(2, ctx.notifications.countUnread(ann.getId()));
        assertTrue(ctx.notifications.exists(ann.getId(), "Hello"));
        ctx.notifications.markAllRead(ann.getId());
        assertEquals(0, ctx.notifications.countUnread(ann.getId()));
        assertEquals("World", ctx.notifications.findByMember(ann.getId()).get(0).message());
    }

    @Test
    void dueDateNotifierWorksAgainstTheRealDatabase() throws LibraryException {
        Book b = addBook("Dune", 1);
        ctx.library.borrow(ann.getId(), b.id());
        ctx.database.update("UPDATE transactions SET due_date = ?", java.time.LocalDate.now().plusDays(1));
        assertEquals(1, ctx.notifier.runOnce());
        assertEquals(0, ctx.notifier.runOnce());
    }
}
