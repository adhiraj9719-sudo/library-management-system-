package com.library.dao;

import com.library.exception.LibraryException;
import java.util.List;

public interface Searchable<T> {

    /** @param field which attribute to search; unknown names fall back to the default one */
    List<T> search(String field, String keyword) throws LibraryException;
}
