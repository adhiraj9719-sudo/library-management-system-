package com.library.dao;

import com.library.model.Book;

public interface BookDAO extends GenericDAO<Book>, Searchable<Book> {
}
