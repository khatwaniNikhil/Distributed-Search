package com.nikhil.distributedsearch.service;

import co.elastic.clients.elasticsearch.core.SearchResponse;
import com.nikhil.distributedsearch.model.Book;
import com.nikhil.distributedsearch.exception.DuplicateIsbnException;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

public interface BookService {

    List<Book> searchBooks(String query);

    Optional<Book> getById(String id) throws IOException;

    void deleteById(String id);

    Optional<Book> getByIsbn(String isbn) throws IOException;

    String create(Book book) throws DuplicateIsbnException;

    SearchResponse<Book> fuzzySearch(String queryText) throws IOException;

    void deleteAll();
}
