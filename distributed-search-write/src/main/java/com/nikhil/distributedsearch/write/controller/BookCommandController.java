package com.nikhil.distributedsearch.write.controller;

import com.nikhil.distributedsearch.common.dto.*;
import com.nikhil.distributedsearch.common.model.Book;
import com.nikhil.distributedsearch.common.model.Genre;
import com.nikhil.distributedsearch.common.model.Ratings;
import com.nikhil.distributedsearch.write.exception.DuplicateIsbnException;
import com.nikhil.distributedsearch.write.service.BookCommandService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * REST controller for book command/write operations.
 * Handles POST and DELETE endpoints.
 */
@RestController
@RequestMapping("/v1/books")
public class BookCommandController {

    private static final Logger log = LoggerFactory.getLogger(BookCommandController.class);
    private final BookCommandService bookCommandService;

    public BookCommandController(BookCommandService bookCommandService) {
        this.bookCommandService = bookCommandService;
    }

    /**
     * Create a new book
     * Returns: JSON response with created book ID
     */
    @PostMapping
    public ResponseEntity<ApiResponse<BookCreateResponse>> createBook(@Valid @RequestBody BookDto bookDto) 
            throws DuplicateIsbnException {
        log.info("POST request to create book with ISBN: {}", bookDto.getIsbn());
        
        Book book = BookDto.transform(bookDto);
        String bookId = bookCommandService.create(book);
        
        BookCreateResponse createResponse = BookCreateResponse.fromBook(bookId, book);
        
        ApiResponse<BookCreateResponse> response = ApiResponse.success(
            "Book created successfully", 
            createResponse
        );
        response.setCorrelationId(MDC.get("correlationId"));
        
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Handle OPTIONS preflight requests for CORS
     */
    @RequestMapping(method = RequestMethod.OPTIONS, value = {"", "/{id}"})
    public ResponseEntity<?> handleOptions(@PathVariable(value = "id", required = false) String id) {
        log.debug("OPTIONS request for book with id: {}", id);
        return ResponseEntity.ok()
                .header("Access-Control-Allow-Origin", "*")
                .header("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
                .header("Access-Control-Allow-Headers", "*")
                .build();
    }

    /**
     * Delete a book by ID
     * Returns: JSON response with deletion status
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<BookDeleteResponse>> deleteBook(@PathVariable("id") String id) {
        log.info("DELETE request for book with id: {}", id);
        
        bookCommandService.deleteById(id);
        
        BookDeleteResponse deleteResponse = new BookDeleteResponse(id);
        
        ApiResponse<BookDeleteResponse> response = ApiResponse.success(
            "Book deleted successfully", 
            deleteResponse
        );
        response.setCorrelationId(MDC.get("correlationId"));
        
        return ResponseEntity.ok(response);
    }

    /**
     * DTO for creating/updating books
     */
    public static class BookDto {

        @NotBlank(message = "Title is required")
        private String title;

        @NotBlank(message = "Author name is required")
        private String authorName;

        @NotBlank(message = "ISBN is required")
        private String isbn;

        private String genre;
        
        private String ratings;

        public static Book transform(BookDto bookDto) {
            Book book = new Book();
            // Generate a UUID for the book ID to ensure uniqueness
            book.setId(java.util.UUID.randomUUID().toString());
            book.setTitle(bookDto.title);
            book.setAuthorName(bookDto.authorName);
            book.setIsbn(bookDto.isbn);
            
            // Convert string to enum
            if (bookDto.genre != null) {
                book.setGenre(Genre.valueOf(bookDto.genre.toUpperCase()));
            }
            if (bookDto.ratings != null) {
                book.setRatings(Ratings.valueOf(bookDto.ratings.toUpperCase()));
            }
            
            return book;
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
    }
}
