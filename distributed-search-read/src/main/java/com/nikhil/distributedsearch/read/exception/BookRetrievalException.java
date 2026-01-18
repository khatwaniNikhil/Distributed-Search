package com.nikhil.distributedsearch.read.exception;

import com.nikhil.distributedsearch.common.exception.BookServiceException;

/**
 * Exception thrown when retrieving a book from Elasticsearch fails.
 */
public class BookRetrievalException extends BookServiceException {
    public BookRetrievalException(String message, Throwable cause) {
        super(message, "BOOK_RETRIEVAL_FAILED", cause);
    }
    
    public BookRetrievalException(String message) {
        super(message, "BOOK_RETRIEVAL_FAILED");
    }
}
