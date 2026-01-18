package com.nikhil.distributedsearch.write.exception;

import com.nikhil.distributedsearch.common.exception.BookServiceException;

/**
 * Exception thrown when creating a book in Elasticsearch fails.
 */
public class BookCreationException extends BookServiceException {
    public BookCreationException(String message, Throwable cause) {
        super(message, "BOOK_CREATION_FAILED", cause);
    }
    
    public BookCreationException(String message) {
        super(message, "BOOK_CREATION_FAILED");
    }
}
