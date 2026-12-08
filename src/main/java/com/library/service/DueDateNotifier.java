package com.library.service;

import com.library.dao.LoanDAO;
import com.library.dao.NotificationDAO;
import com.library.exception.LibraryException;
import com.library.model.LoanRecord;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Background thread that warns members about loans due within two days and loans that are overdue. */
public class DueDateNotifier {

    private final LoanDAO loans;
    private final NotificationDAO notifications;
    private final Clock clock;
    private ScheduledExecutorService scheduler;

    public DueDateNotifier(LoanDAO loans, NotificationDAO notifications, Clock clock) {
        this.loans = loans;
        this.notifications = notifications;
        this.clock = clock;
    }

    public synchronized void start() {
        if (scheduler != null) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "due-date-notifier");
            t.setDaemon(true); // never keeps the application open after the windows close
            return t;
        });
        scheduler.scheduleWithFixedDelay(() -> {
            try {
                runOnce();
            } catch (LibraryException | RuntimeException e) {
                System.getLogger(DueDateNotifier.class.getName()).log(System.Logger.Level.WARNING,
                        "Due-date check failed: " + e.getMessage());
            }
        }, 1, 60, TimeUnit.MINUTES);
    }

    public synchronized void stop() {
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }

    /** Synchronized so the hourly run and a manual "run now" can never overlap. Returns reminders created. */
    public synchronized int runOnce() throws LibraryException {
        LocalDate today = LocalDate.now(clock);
        int created = 0;
        for (LoanRecord loan : loans.findActive()) {
            long daysLeft = ChronoUnit.DAYS.between(today, loan.dueDate());
            String message;
            if (daysLeft < 0) {
                message = "Overdue: '" + loan.bookTitle() + "' was due on " + loan.dueDate() + ". Please return it.";
            } else if (daysLeft <= 2) {
                message = "Reminder: '" + loan.bookTitle() + "' is due on " + loan.dueDate() + ".";
            } else {
                continue;
            }
            if (!notifications.exists(loan.memberId(), message)) {
                notifications.add(loan.memberId(), message);
                created++;
            }
        }
        return created;
    }
}
