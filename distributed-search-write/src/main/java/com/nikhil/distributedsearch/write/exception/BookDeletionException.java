package com.nikhil.distributedsearch.write.exception;

import com.nikhil.distributedsearch.common.exception.BookServiceException;

/**
 * Exception thrown when deleting a book from Elasticsearch fails.
 */
public class BookDeletionException extends BookServiceException {
    public BookDeletionException(String message, Throwable cause) {
        super(message, "BOOK_DELETION_FAILED", cause);
    }
    
    public BookDeletionException(String message) {
        super(message, "BOOK_DELETION_FAILED");
    }
}
