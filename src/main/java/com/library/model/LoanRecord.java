package com.library.model;

import java.time.LocalDate;

/** One borrowing of one book. A loan with no return date is still active. */
public record LoanRecord(int id, int bookId, String bookTitle, int memberId, String memberName,
                         LocalDate borrowDate, LocalDate dueDate, LocalDate returnDate) {

    public boolean isActive() {
        return returnDate == null;
    }

    public boolean isOverdue(LocalDate today) {
        return isActive() && dueDate.isBefore(today);
    }

    public String status(LocalDate today) {
        if (!isActive()) {
            return "Returned";
        }
        return isOverdue(today) ? "Overdue" : "On loan";
    }
}
