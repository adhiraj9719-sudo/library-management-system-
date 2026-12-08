package com.library.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.library.exception.LibraryException;
import com.library.exception.ValidationException;
import com.library.model.Book;
import com.library.model.LoanRecord;
import com.library.model.Member;
import com.library.service.LibraryService.Report;
import com.library.support.FakeDaos;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LibraryServiceTest {

    private FakeDaos daos;
    private LibraryService library;
    private Member ann;

    @BeforeEach
    void setUp() {
        daos = new FakeDaos();
        library = new LibraryService(daos.books, daos.users, daos.loans, daos.notifications, 14, 5);
        ann = daos.users.addMemberWithHash("Ann", "ann@example.com", "x");
    }

    @Test
    void addBookTrimsAndValidates() throws LibraryException {
        Book b = library.addBook("  Dune ", " Frank Herbert", "Sci-Fi ", 3);
        assertEquals("Dune", b.title());
        assertEquals(3, b.availableCopies());
        assertThrows(ValidationException.class, () -> library.addBook("", "A", "G", 1));
        assertThrows(ValidationException.class, () -> library.addBook("T", "A", "G", -1));
        assertThrows(ValidationException.class, () -> library.addBook("T".repeat(201), "A", "G", 1));
    }

    @Test
    void changingTotalCopiesKeepsTheOnLoanCountConsistent() throws LibraryException {
        Book b = library.addBook("Dune", "FH", "Sci-Fi", 3);
        library.borrow(ann.getId(), b.id());                       // 1 on loan, 2 on shelf
        library.updateBook(b.id(), "Dune", "FH", "Sci-Fi", 5);     // 4 on shelf
        assertEquals(4, daos.books.findById(b.id()).orElseThrow().availableCopies());
        assertThrows(ValidationException.class, () -> library.updateBook(b.id(), "Dune", "FH", "Sci-Fi", 0));
    }

    @Test
    void aBookWithHistoryCannotBeDeleted() throws LibraryException {
        Book used = library.addBook("Used", "A", "G", 1);
        Book unused = library.addBook("Unused", "A", "G", 1);
        LoanRecord loan = library.borrow(ann.getId(), used.id());
        library.giveBack(loan.id(), ann.getId());
        assertThrows(ValidationException.class, () -> library.deleteBook(used.id()));
        library.deleteBook(unused.id());
        assertEquals(1, library.listBooks().size());
    }

    @Test
    void aMemberWithBooksOutCannotBeDeleted() throws LibraryException {
        Book b = library.addBook("Dune", "FH", "Sci-Fi", 2);
        LoanRecord loan = library.borrow(ann.getId(), b.id());
        assertThrows(ValidationException.class, () -> library.deleteMember(ann.getId()));
        library.giveBack(loan.id(), null);
        library.deleteMember(ann.getId());
        assertTrue(library.listMembers().isEmpty());
        assertThrows(ValidationException.class, () -> library.deleteMember(999));
    }

    @Test
    void borrowingCreatesAnAlertForTheMember() throws LibraryException {
        Book b = library.addBook("Dune", "FH", "Sci-Fi", 2);
        LoanRecord loan = library.borrow(ann.getId(), b.id());
        assertEquals(LocalDate.now().plusDays(14), loan.dueDate());
        assertEquals(1, daos.notifications.countUnread(ann.getId()));
        assertTrue(daos.notifications.rows.get(0).message().contains("Dune"));
    }

    @Test
    void membersCanOnlyReturnTheirOwnLoans() throws LibraryException {
        Member bob = daos.users.addMemberWithHash("Bob", "bob@example.com", "x");
        Book b = library.addBook("Dune", "FH", "Sci-Fi", 2);
        LoanRecord loan = library.borrow(ann.getId(), b.id());
        assertThrows(ValidationException.class, () -> library.giveBack(loan.id(), bob.getId()));
        library.giveBack(loan.id(), ann.getId());
        assertEquals(2, daos.books.findById(b.id()).orElseThrow().availableCopies());
    }

    @Test
    void searchFallsBackToTheFullListForABlankQuery() throws LibraryException {
        library.addBook("Dune", "Frank Herbert", "Sci-Fi", 1);
        library.addBook("Emma", "Jane Austen", "Classic", 1);
        assertEquals(2, library.searchBooks("title", "  ").size());
        assertEquals(1, library.searchBooks("author", "austen").size());
        assertEquals("Emma", library.searchBooks("genre", "class").get(0).title());
    }

    @Test
    void reportCountsStockLoansOverdueAndRanksTheMostBorrowed() throws LibraryException {
        Book dune = library.addBook("Dune", "FH", "Sci-Fi", 2);
        Book emma = library.addBook("Emma", "JA", "Classic", 1);
        library.addBook("Solaris", "SL", "Sci-Fi", 0);
        library.borrow(ann.getId(), emma.id());                                  // active, emma now out of stock
        daos.loans.addRaw(dune.id(), ann.getId(), LocalDate.now().minusDays(30), LocalDate.now().minusDays(16), null); // overdue
        daos.loans.addRaw(dune.id(), ann.getId(), LocalDate.now().minusDays(60), LocalDate.now().minusDays(46), LocalDate.now().minusDays(40));
        Report r = library.report();
        assertEquals(3, r.titles());
        assertEquals(3, r.copies());
        assertEquals(2, r.activeLoans());
        assertEquals(1, r.overdue());
        assertEquals(2L, r.titlesPerGenre().get("Sci-Fi"));
        assertEquals(List.of("Dune", "Emma"), List.copyOf(r.topBorrowed().keySet()));
        assertEquals(2, r.outOfStock().size());   // Emma and Solaris
    }

    @Test
    void csvExportNeutralisesSpreadsheetFormulas() throws LibraryException {
        library.addBook("=HYPERLINK(\"http://evil\")", "A \"quoted\" author", "G", 1);
        String csv = library.inventoryCsv();
        assertTrue(csv.startsWith("\"ID\",\"Title\""));
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"http://evil\"\")\""), csv);
        assertTrue(csv.contains("\"A \"\"quoted\"\" author\""), csv);
        assertFalse(csv.contains("\"=HYPERLINK"));
    }
}
