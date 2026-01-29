package com.nikhil.distributedsearch.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.nikhil.distributedsearch.common.model.Book;
import java.util.List;

public class BookResponse {
    private String id;
    private String title;
    private String authorName;
    private String isbn;
    private String genre;
    private String ratings;
    
    // Highlight fields - always include even if null for debugging
    @JsonInclude(JsonInclude.Include.ALWAYS)
    private List<String> highlightedTitle;
    @JsonInclude(JsonInclude.Include.ALWAYS)
    private List<String> highlightedAuthor;

    public BookResponse() {
    }

    public BookResponse(Book book) {
        this.id = book.getId();
        this.title = book.getTitle();
        this.authorName = book.getAuthorName();
        this.isbn = book.getIsbn();
        this.genre = book.getGenre() != null ? book.getGenre().name() : null;
        this.ratings = book.getRatings() != null ? book.getRatings().name() : null;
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

    public String getGenre() {
        return genre;
    }

    public void setGenre(String genre) {
        this.genre = genre;
    }

    public String getRatings() {
        return ratings;
    }

    public void setRatings(String ratings) {
        this.ratings = ratings;
    }

    public List<String> getHighlightedTitle() {
        return highlightedTitle;
    }

    public void setHighlightedTitle(List<String> highlightedTitle) {
        this.highlightedTitle = highlightedTitle;
    }

    public List<String> getHighlightedAuthor() {
        return highlightedAuthor;
    }

    public void setHighlightedAuthor(List<String> highlightedAuthor) {
        this.highlightedAuthor = highlightedAuthor;
    }
}
