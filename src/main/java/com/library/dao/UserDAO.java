package com.library.dao;

import com.library.exception.LibraryException;
import com.library.model.Person;
import java.util.List;
import java.util.Optional;

/** Librarians and members share one table; the role column decides which subclass a row becomes. */
public interface UserDAO extends GenericDAO<Person> {

    Optional<Person> findByEmail(String email) throws LibraryException;

    List<Person> findMembers() throws LibraryException;

    boolean existsLibrarian() throws LibraryException;

    void updatePasswordHash(int userId, String passwordHash) throws LibraryException;
}
