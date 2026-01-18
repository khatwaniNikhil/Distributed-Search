package com.nikhil.distributedsearch.controller;

import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.nikhil.distributedsearch.model.Book;
import com.nikhil.distributedsearch.service.BookService;
import com.nikhil.distributedsearch.exception.BookNotFoundException;
import com.nikhil.distributedsearch.exception.DuplicateIsbnException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/v1/books")
public class BookController {

    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    @ResponseStatus(HttpStatus.OK)
    @GetMapping(value = "/{id}")
    public Book getBookById(@PathVariable String id) throws BookNotFoundException, IOException {
        return bookService.getById(id).orElseThrow(() -> new BookNotFoundException("No document found with id: " + id));
    }

    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping(value = "/{id}")
    public void deleteBook(@PathVariable String id) {
        bookService.deleteById(id);
    }

    @ResponseStatus(HttpStatus.ACCEPTED)
    @PostMapping
    public String createBook(@Valid @RequestBody BookDto book) throws DuplicateIsbnException {
        return bookService.create(BookDto.transform(book));
    }

    @GetMapping("/search")
    public List<Book> searchBooks(@RequestParam String q) {
        return bookService.searchBooks(q);
    }

    @GetMapping("/fuzzysearch")
    public List<Book> fuzzySearch(@RequestParam String approxTitle) throws IOException {
        SearchResponse<Book> searchResponse = bookService.fuzzySearch(approxTitle);
        List<Hit<Book>> hitList = searchResponse.hits().hits();

        List<Book> bookList = new ArrayList<>();
        for(Hit<Book> hit : hitList){
            bookList.add(hit.source());
        }

        return bookList;
    }

    public static class BookDto {

        @NotBlank
        private String title;

        @NotBlank
        private String authorName;

        @NotBlank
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
