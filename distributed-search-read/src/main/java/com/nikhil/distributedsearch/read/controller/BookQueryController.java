package com.nikhil.distributedsearch.read.controller;

import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.nikhil.distributedsearch.common.dto.*;
import com.nikhil.distributedsearch.common.model.Book;
import com.nikhil.distributedsearch.read.exception.BookNotFoundException;
import com.nikhil.distributedsearch.read.service.BookFacetedSearchService;
import com.nikhil.distributedsearch.read.service.BookQueryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * REST controller for book query/read operations.
 * Handles all GET endpoints.
 */
@RestController
@RequestMapping("/v1/books")
public class BookQueryController {

    private static final Logger log = LoggerFactory.getLogger(BookQueryController.class);
    private final BookQueryService bookQueryService;
    private final BookFacetedSearchService bookFacetedSearchService;

    public BookQueryController(BookQueryService bookQueryService, BookFacetedSearchService bookFacetedSearchService) {
        this.bookQueryService = bookQueryService;
        this.bookFacetedSearchService = bookFacetedSearchService;
    }

    /**
     * Get a book by ID
     * Returns: JSON response with book data
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BookResponse>> getBookById(@PathVariable("id") String id) 
            throws BookNotFoundException, IOException {
        log.debug("GET request for book with id: {}", id);
        
        Book book = bookQueryService.getById(id)
                .orElseThrow(() -> new BookNotFoundException("No book found with id: " + id));
        
        BookResponse bookResponse = BookResponse.fromBook(book);
        ApiResponse<BookResponse> response = ApiResponse.success("Book retrieved successfully", bookResponse);
        response.setCorrelationId(MDC.get("correlationId"));
        
        return ResponseEntity.ok(response);
    }

    /**
     * Search books by query text
     * Returns: JSON response with list of books and search metadata
     */
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<BookSearchResponse>> searchBooks(
            @RequestParam("q") String q,
            @RequestParam(value = "genres", required = false) List<String> genres,
            @RequestParam(value = "ratings", required = false) List<String> ratings) throws IOException {
        log.debug("Search request with query: {}, genres: {}, ratings: {}", q, genres, ratings);
        
        SearchResponse<Book> searchResponse = bookQueryService.searchBooksWithHighlights(q, 
                genres != null ? genres : new ArrayList<>(), 
                ratings != null ? ratings : new ArrayList<>());
        
        List<Hit<Book>> hits = searchResponse.hits().hits();
        
        List<BookResponse> bookResponses = hits.stream()
                .map(hit -> {
                    BookResponse bookResponse = BookResponse.fromBook(hit.source());
                    
                    // Debug logging
                    log.debug("Processing hit for book: {}, highlight present: {}", 
                              hit.source().getTitle(), hit.highlight() != null);
                    if (hit.highlight() != null) {
                        log.debug("Highlight keys: {}", hit.highlight().keySet());
                    }
                    
                    // Extract highlights if available
                    if (hit.highlight() != null && !hit.highlight().isEmpty()) {
                        Map<String, List<String>> highlights = hit.highlight();
                        
                        // Set highlighted title
                        if (highlights.containsKey("title")) {
                            bookResponse.setHighlightedTitle(highlights.get("title"));
                            log.debug("Set highlighted title: {}", highlights.get("title"));
                        }
                        
                        // Set highlighted author
                        if (highlights.containsKey("authorName")) {
                            bookResponse.setHighlightedAuthor(highlights.get("authorName"));
                            log.debug("Set highlighted author: {}", highlights.get("authorName"));
                        }
                    }
                    
                    return bookResponse;
                })
                .collect(Collectors.toList());
        
        BookSearchResponse bookSearchResponse = new BookSearchResponse(bookResponses, q);
        
        ApiResponse<BookSearchResponse> response = ApiResponse.success(
            String.format("Found %d books matching query", bookResponses.size()),
            bookSearchResponse
        );
        response.setCorrelationId(MDC.get("correlationId"));
        
        return ResponseEntity.ok(response);
    }

    /**
     * Fuzzy search books by approximate title
     * Returns: JSON response with list of books and search metadata
     */
    @GetMapping("/fuzzysearch")
    public ResponseEntity<ApiResponse<BookSearchResponse>> fuzzySearch(
            @RequestParam("approxTitle") String approxTitle,
            @RequestParam(value = "genres", required = false) List<String> genres,
            @RequestParam(value = "ratings", required = false) List<String> ratings) 
            throws IOException {
        log.debug("Fuzzy search request with approxTitle: {}, genres: {}, ratings: {}", 
                  approxTitle, genres, ratings);
        
        SearchResponse<Book> searchResponse = bookQueryService.fuzzySearch(approxTitle,
                genres != null ? genres : new ArrayList<>(), 
                ratings != null ? ratings : new ArrayList<>());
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

    @GetMapping("/facets")
    public ResponseEntity<Map<String, List<FacetsDTO>>> getFacets(
            @RequestParam(value = "text", required = false, defaultValue = "") String text,
            @RequestParam(value = "approxTitle", required = false, defaultValue = "") String approxTitle,
            @RequestParam(value = "genres", required = false) List<String> genres,
            @RequestParam(value = "ratings", required = false) List<String> ratings) throws IOException {
        
        SearchDTO searchDTO = new SearchDTO();
        // Use approxTitle if provided, otherwise use text
        String searchText = !approxTitle.isEmpty() ? approxTitle : text;
        searchDTO.setText(searchText);
        searchDTO.setUseFuzzy(!approxTitle.isEmpty()); // Set fuzzy flag if approxTitle is used
        searchDTO.setGenres(genres != null ? genres : new ArrayList<>());
        searchDTO.setRatings(ratings != null ? ratings : new ArrayList<>());
        
        return ResponseEntity.ok(bookFacetedSearchService.getFacets(searchDTO));
    }
}
