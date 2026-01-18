package com.nikhil.distributedsearch.read.exception;

import com.nikhil.distributedsearch.common.dto.ErrorResponse;
import com.nikhil.distributedsearch.common.exception.GlobalExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/**
 * Exception handler for read-specific exceptions.
 */
@ControllerAdvice
public class ReadExceptionHandler extends GlobalExceptionHandler {
    
    private static final Logger log = LoggerFactory.getLogger(ReadExceptionHandler.class);
    
    @ExceptionHandler(BookNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleBookNotFoundException(
            BookNotFoundException ex, HttpServletRequest request) {
        log.warn("Book not found: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(createErrorResponse(HttpStatus.NOT_FOUND, ex.getMessage(),
                        "BOOK_NOT_FOUND", request.getRequestURI()));
    }
    
    @ExceptionHandler(BookRetrievalException.class)
    public ResponseEntity<ErrorResponse> handleBookRetrievalException(
            BookRetrievalException ex, HttpServletRequest request) {
        log.error("Book retrieval failed: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(createErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR, 
                        ex.getMessage(), ex.getErrorCode(), request.getRequestURI()));
    }
}
