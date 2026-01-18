package com.nikhil.distributedsearch.common.service;

import com.nikhil.distributedsearch.common.model.Book;

import java.util.Optional;

/**
 * Service interface for checking book ISBN existence.
 * Used by write operations to prevent duplicate ISBNs.
 */
public interface BookIsbnCheckService {
    
    /**
     * Check if a book with the given ISBN exists.
     * @param isbn the ISBN to check
     * @return Optional containing the book if found, empty otherwise
     */
    Optional<Book> getByIsbn(String isbn);
}
