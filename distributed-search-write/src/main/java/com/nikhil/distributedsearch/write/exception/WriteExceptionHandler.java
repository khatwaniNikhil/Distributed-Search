package com.nikhil.distributedsearch.write.exception;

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
 * Exception handler for write-specific exceptions.
 */
@ControllerAdvice
public class WriteExceptionHandler extends GlobalExceptionHandler {
    
    private static final Logger log = LoggerFactory.getLogger(WriteExceptionHandler.class);
    
    @ExceptionHandler(DuplicateIsbnException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateIsbnException(
            DuplicateIsbnException ex, HttpServletRequest request) {
        log.warn("Duplicate ISBN attempted: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(createErrorResponse(HttpStatus.CONFLICT, ex.getMessage(),
                        "DUPLICATE_ISBN", request.getRequestURI()));
    }
    
    @ExceptionHandler(BookCreationException.class)
    public ResponseEntity<ErrorResponse> handleBookCreationException(
            BookCreationException ex, HttpServletRequest request) {
        log.error("Book creation failed: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(createErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR, 
                        ex.getMessage(), ex.getErrorCode(), request.getRequestURI()));
    }
    
    @ExceptionHandler(BookDeletionException.class)
    public ResponseEntity<ErrorResponse> handleBookDeletionException(
            BookDeletionException ex, HttpServletRequest request) {
        log.error("Book deletion failed: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(createErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR, 
                        ex.getMessage(), ex.getErrorCode(), request.getRequestURI()));
    }
}
