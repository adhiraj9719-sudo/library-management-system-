package com.library.dao;

import com.library.exception.LibraryException;
import com.library.model.LoanRecord;
import java.util.List;

public interface LoanDAO {

    /**
     * Issues a book in one database transaction: the book row is locked, the rules are checked, the
     * loan is recorded and the stock is reduced, or nothing changes at all.
     */
    LoanRecord borrow(int bookId, int memberId, int loanDays, int maxActiveLoans) throws LibraryException;

    /** Marks the loan returned and puts the copy back in stock, atomically. */
    void giveBack(int loanId) throws LibraryException;

    List<LoanRecord> findAll() throws LibraryException;

    List<LoanRecord> findByMember(int memberId) throws LibraryException;

    List<LoanRecord> findActive() throws LibraryException;

    int countForBook(int bookId) throws LibraryException;
}
