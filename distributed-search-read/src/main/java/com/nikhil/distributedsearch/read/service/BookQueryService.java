package com.nikhil.distributedsearch.read.service;

import co.elastic.clients.elasticsearch.core.SearchResponse;
import com.nikhil.distributedsearch.common.model.Book;
import com.nikhil.distributedsearch.common.service.BookIsbnCheckService;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Service interface for read/query operations on books.
 */
public interface BookQueryService extends BookIsbnCheckService {

    /**
     * Get a book by its ID.
     */
    Optional<Book> getById(String id) throws IOException;

    /**
     * Search books by query string.
     */
    List<Book> searchBooks(String query);

    /**
     * Search books by query string with filters.
     */
    List<Book> searchBooks(String query, List<String> genres, List<String> ratings);

    /**
     * Fuzzy search books by approximate title.
     */
    SearchResponse<Book> fuzzySearch(String queryText) throws IOException;

    /**
     * Fuzzy search books by approximate title with filters.
     */
    SearchResponse<Book> fuzzySearch(String queryText, List<String> genres, List<String> ratings) throws IOException;
}
