package com.nikhil.distributedsearch.controller;

import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.nikhil.distributedsearch.dto.*;
import com.nikhil.distributedsearch.model.Book;
import com.nikhil.distributedsearch.service.BookService;
import com.nikhil.distributedsearch.exception.BookNotFoundException;
import com.nikhil.distributedsearch.exception.DuplicateIsbnException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/v1/books")
public class BookController {

    private static final Logger log = LoggerFactory.getLogger(BookController.class);
    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    /**
     * Get a book by ID
     * Returns: JSON response with book data
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BookResponse>> getBookById(@PathVariable String id) 
            throws BookNotFoundException, IOException {
        log.debug("GET request for book with id: {}", id);
        
        Book book = bookService.getById(id)
                .orElseThrow(() -> new BookNotFoundException("No book found with id: " + id));
        
        BookResponse bookResponse = BookResponse.fromBook(book);
        ApiResponse<BookResponse> response = ApiResponse.success("Book retrieved successfully", bookResponse);
        response.setCorrelationId(MDC.get("correlationId"));
        
        return ResponseEntity.ok(response);
    }

    /**
     * Delete a book by ID
     * Returns: JSON response with deletion status
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<BookDeleteResponse>> deleteBook(@PathVariable String id) {
        log.info("DELETE request for book with id: {}", id);
        
        bookService.deleteById(id);
        
        BookDeleteResponse deleteResponse = new BookDeleteResponse(id);
        
        ApiResponse<BookDeleteResponse> response = ApiResponse.success(
            "Book deleted successfully", 
            deleteResponse
        );
        response.setCorrelationId(MDC.get("correlationId"));
        
        return ResponseEntity.ok(response);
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
        String bookId = bookService.create(book);
        
        // Option 1: Detailed response with book details (recommended for SPAs/mobile)
        BookCreateResponse createResponse = BookCreateResponse.fromBook(bookId, book);
        
        // Option 2: Minimal response with just ID (uncomment to use)
        // BookCreateResponse createResponse = BookCreateResponse.withId(bookId);
        
        ApiResponse<BookCreateResponse> response = ApiResponse.success(
            "Book created successfully", 
            createResponse
        );
        response.setCorrelationId(MDC.get("correlationId"));
        
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Search books by query text
     * Returns: JSON response with list of books and search metadata
     */
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<BookSearchResponse>> searchBooks(@RequestParam String q) {
        log.debug("Search request with query: {}", q);
        
        List<Book> books = bookService.searchBooks(q);
        
        List<BookResponse> bookResponses = books.stream()
                .map(BookResponse::fromBook)
                .collect(Collectors.toList());
        
        BookSearchResponse searchResponse = new BookSearchResponse(bookResponses, q);
        
        ApiResponse<BookSearchResponse> response = ApiResponse.success(
            String.format("Found %d books matching query", bookResponses.size()),
            searchResponse
        );
        response.setCorrelationId(MDC.get("correlationId"));
        
        return ResponseEntity.ok(response);
    }

    /**
     * Fuzzy search books by approximate title
     * Returns: JSON response with list of books and search metadata
     */
    @GetMapping("/fuzzysearch")
    public ResponseEntity<ApiResponse<BookSearchResponse>> fuzzySearch(@RequestParam String approxTitle) 
            throws IOException {
        log.debug("Fuzzy search request with approxTitle: {}", approxTitle);
        
        SearchResponse<Book> searchResponse = bookService.fuzzySearch(approxTitle);
        List<Hit<Book>> hitList = searchResponse.hits().hits();
        
        List<BookResponse> bookResponses = hitList.stream()
                .map(Hit::source)
                .map(BookResponse::fromBook)
                .collect(Collectors.toList());
        
        BookSearchResponse fuzzySearchResponse = new BookSearchResponse(bookResponses, approxTitle);
        
        ApiResponse<BookSearchResponse> response = ApiResponse.success(
            String.format("Found %d books with fuzzy search", bookResponses.size()),
            fuzzySearchResponse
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

        static Book transform(BookDto bookDto) {
            Book book = new Book();
            book.setTitle(bookDto.title);
            book.setAuthorName(bookDto.authorName);
            book.setIsbn(bookDto.isbn);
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
    }
}
