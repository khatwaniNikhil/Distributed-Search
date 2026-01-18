package com.nikhil.distributedsearch.common.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.WriteTypeHint;

@Document(indexName = "books", writeTypeHint = WriteTypeHint.FALSE)
public class Book {

    @Id
    private String id;

    @Field(type = FieldType.Text)
    private String tenantId;

    @Field(type = FieldType.Text)
    private String title;

    @Field(type = FieldType.Text)
    private String authorName;

    @Field(type = FieldType.Text)
    private String isbn;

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
