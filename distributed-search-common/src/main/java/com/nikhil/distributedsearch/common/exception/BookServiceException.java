package com.nikhil.distributedsearch.common.exception;

/**
 * Base exception class for all book service-related exceptions.
 * Provides error code support for categorizing errors.
 */
public class BookServiceException extends RuntimeException {
    private final String errorCode;
    
    public BookServiceException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
    }
    
    public BookServiceException(String message, String errorCode, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
    
    public String getErrorCode() {
        return errorCode;
    }
}
