package com.nikhil.distributedsearch.common.exception;

/**
 * Exception thrown when a search operation in Elasticsearch fails.
 */
public class SearchOperationException extends BookServiceException {
    public SearchOperationException(String message, Throwable cause) {
        super(message, "SEARCH_OPERATION_FAILED", cause);
    }
    
    public SearchOperationException(String message) {
        super(message, "SEARCH_OPERATION_FAILED");
    }
}
