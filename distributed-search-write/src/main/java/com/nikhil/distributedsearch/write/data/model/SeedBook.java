package com.nikhil.distributedsearch.write.data.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Data transfer object for seed data books.
 * Separate from domain model to allow flexible data sources.
 */
public class SeedBook {
    
    @JsonProperty("id")
    private String id;
    
    @JsonProperty("title")
    private String title;
    
    @JsonProperty("authorName")
    private String authorName;
    
    @JsonProperty("isbn")
    private String isbn;
    
    @JsonProperty("genre")
    private String genre;
    
    @JsonProperty("ratings")
    private String ratings;

    // Constructors
    public SeedBook() {
    }

    public SeedBook(String id, String title, String authorName, String isbn, String genre, String ratings) {
        this.id = id;
        this.title = title;
        this.authorName = authorName;
        this.isbn = isbn;
        this.genre = genre;
        this.ratings = ratings;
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

    @Override
    public String toString() {
        return "SeedBook{" +
                "id='" + id + '\'' +
                ", title='" + title + '\'' +
                ", authorName='" + authorName + '\'' +
                ", isbn='" + isbn + '\'' +
                ", genre='" + genre + '\'' +
                ", ratings='" + ratings + '\'' +
                '}';
    }
}
