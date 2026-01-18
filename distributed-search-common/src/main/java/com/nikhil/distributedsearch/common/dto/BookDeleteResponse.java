package com.nikhil.distributedsearch.common.dto;

/**
 * Response DTO for book deletion operations.
 * Contains only the resource identifier - operational messages belong in ApiResponse.message
 * The 'deleted' flag is optional since ApiResponse.success already indicates operation status
 */
public class BookDeleteResponse {
    private String id;

    public BookDeleteResponse() {
    }

    public BookDeleteResponse(String id) {
        this.id = id;
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }
}
