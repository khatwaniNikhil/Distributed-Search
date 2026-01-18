package com.nikhil.distributedsearch.common.dto;

import com.nikhil.distributedsearch.common.model.Book;

public class BookResponse {
    private String id;
    private String title;
    private String authorName;
    private String isbn;

    public BookResponse() {
    }

    public BookResponse(Book book) {
        this.id = book.getId();
        this.title = book.getTitle();
        this.authorName = book.getAuthorName();
        this.isbn = book.getIsbn();
    }

    public static BookResponse fromBook(Book book) {
        return new BookResponse(book);
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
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

    public String getIsbn() {
        return isbn;
    }

    public void setIsbn(String isbn) {
        this.isbn = isbn;
    }
}
