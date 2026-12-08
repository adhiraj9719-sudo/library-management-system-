package com.library.dao;

import com.library.exception.LibraryException;
import java.util.List;
import java.util.Optional;

/** CRUD contract shared by the data-access classes. */
public interface GenericDAO<T> {

    /** Stores the item and returns the generated id. */
    int add(T item) throws LibraryException;

    void update(T item) throws LibraryException;

    void delete(int id) throws LibraryException;

    Optional<T> findById(int id) throws LibraryException;

    List<T> findAll() throws LibraryException;
}
