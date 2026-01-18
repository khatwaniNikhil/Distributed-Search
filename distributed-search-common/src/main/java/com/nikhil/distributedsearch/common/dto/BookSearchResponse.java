package com.nikhil.distributedsearch.common.dto;

import java.util.List;

public class BookSearchResponse {
    private List<BookResponse> books;
    private int totalResults;
    private String query;

    public BookSearchResponse() {
    }

    public BookSearchResponse(List<BookResponse> books, String query) {
        this.books = books;
        this.totalResults = books != null ? books.size() : 0;
        this.query = query;
    }

    // Getters and Setters
    public List<BookResponse> getBooks() {
        return books;
    }

    public void setBooks(List<BookResponse> books) {
        this.books = books;
        this.totalResults = books != null ? books.size() : 0;
    }

    public int getTotalResults() {
        return totalResults;
    }

    public void setTotalResults(int totalResults) {
        this.totalResults = totalResults;
    }

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }
}
