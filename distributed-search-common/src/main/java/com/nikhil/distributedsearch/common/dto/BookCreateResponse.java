package com.nikhil.distributedsearch.common.dto;

import com.nikhil.distributedsearch.common.model.Book;

/**
 * Response DTO for book creation operations.
 * Contains only the resource identifier - operational messages belong in ApiResponse.message
 */
public class BookCreateResponse {
    private String id;
    private String isbn;
    private String title;
    private String authorName;

    public BookCreateResponse() {
    }

    public BookCreateResponse(String id) {
        this.id = id;
    }

    public BookCreateResponse(String id, String isbn, String title, String authorName) {
        this.id = id;
        this.isbn = isbn;
        this.title = title;
        this.authorName = authorName;
    }

    /**
     * Create response from book and generated ID
     * Includes book details for client convenience
     */
    public static BookCreateResponse fromBook(String id, Book book) {
        return new BookCreateResponse(
            id,
            book.getIsbn(),
            book.getTitle(),
            book.getAuthorName()
        );
    }

    /**
     * Create minimal response with just the ID
     * Use when client doesn't need confirmation details
     */
    public static BookCreateResponse withId(String id) {
        return new BookCreateResponse(id);
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getIsbn() {
        return isbn;
    }

    public void setIsbn(String isbn) {
        this.isbn = isbn;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getAuthorName() {
        return authorName;
    }

    public void setAuthorName(String authorName) {
        this.authorName = authorName;
    }
}
