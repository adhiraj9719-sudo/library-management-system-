package com.library.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.library.exception.LibraryException;
import com.library.model.Book;
import com.library.model.Member;
import com.library.support.FakeDaos;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class DueDateNotifierTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 3, 10);
    private final Clock clock = Clock.fixed(Instant.parse("2026-03-10T09:00:00Z"), ZoneOffset.UTC);

    @Test
    void remindsAboutSoonDueAndOverdueLoansOnlyOnce() throws LibraryException {
        FakeDaos daos = new FakeDaos();
        Member ann = daos.users.addMemberWithHash("Ann", "ann@example.com", "x");
        int soon = daos.books.add(new Book(0, "Soon", "A", "G", 1, 1));
        int late = daos.books.add(new Book(0, "Late", "A", "G", 1, 1));
        int far = daos.books.add(new Book(0, "Far", "A", "G", 1, 1));
        int back = daos.books.add(new Book(0, "Back", "A", "G", 1, 1));
        daos.loans.addRaw(soon, ann.getId(), TODAY.minusDays(12), TODAY.plusDays(1), null);
        daos.loans.addRaw(late, ann.getId(), TODAY.minusDays(20), TODAY.minusDays(6), null);
        daos.loans.addRaw(far, ann.getId(), TODAY, TODAY.plusDays(14), null);
        daos.loans.addRaw(back, ann.getId(), TODAY.minusDays(20), TODAY.minusDays(6), TODAY.minusDays(1));

        DueDateNotifier notifier = new DueDateNotifier(daos.loans, daos.notifications, clock);
        assertEquals(2, notifier.runOnce());
        assertEquals(0, notifier.runOnce(), "running again must not create duplicates");
        assertEquals(2, daos.notifications.findByMember(ann.getId()).size());
        assertTrue(daos.notifications.rows.stream().anyMatch(n -> n.message().startsWith("Overdue: 'Late'")));
        assertTrue(daos.notifications.rows.stream().anyMatch(n -> n.message().startsWith("Reminder: 'Soon'")));
    }
}
