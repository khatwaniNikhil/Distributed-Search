package com.nikhil.distributedsearch.write.service;

import com.nikhil.distributedsearch.common.model.Book;
import com.nikhil.distributedsearch.write.exception.DuplicateIsbnException;

/**
 * Service interface for write/command operations on books.
 */
public interface BookCommandService {

    /**
     * Create a new book.
     * Returns the ID of the created book.
     */
    String create(Book book) throws DuplicateIsbnException;

    /**
     * Delete a book by its ID.
     */
    void deleteById(String id);

    /**
     * Delete all books.
     */
    void deleteAll();
}
