package com.nikhil.distributedsearch.write.service.impl;

import com.nikhil.distributedsearch.write.BookElasticsearchContainer;
import com.nikhil.distributedsearch.common.model.Book;
import com.nikhil.distributedsearch.write.service.BookCommandService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.elasticsearch.client.elc.ElasticsearchTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.testcontainers.elasticsearch.ElasticsearchContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.*;


@Testcontainers
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class DefaultBookServiceIT {

    @Autowired
    private BookCommandService bookService;

    @Autowired
    private ElasticsearchTemplate template;

    @Container
    private static final ElasticsearchContainer elasticsearchContainer = new BookElasticsearchContainer();

    @BeforeAll
    static void setUp() {
        elasticsearchContainer.start();
    }

    @BeforeEach
    void testIsContainerRunning() {
        assertTrue(elasticsearchContainer.isRunning());
        recreateIndex();
    }

//    @Test
//    void testGetBookById() throws DuplicateIsbnException {
//        Book book = bookService.create(createBook("12 rules for life", "Jordan Peterson", 2018, "978-0345816023"));
//        Optional<Book> result = bookService.getById(book.getId());
//        assertTrue(result.isPresent());
//        Book createdBook = result.get();
//        assertNotNull(createdBook);
//        assertEquals("12 rules for life", createdBook.getTitle());
//        assertEquals("Jordan Peterson", createdBook.getAuthorName());
//        assertEquals("978-0345816023", createdBook.getIsbn());
//    }

//    @Test
//    void testGetBookByIsbn() throws DuplicateIsbnException, IOException {
//        bookService.create(createBook("12 rules for life", "Jordan Peterson", 2018, "978-0345816023"));
//        Optional<Book> result = bookService.getByIsbn("978-0345816023");
//        assertTrue(result.isPresent());
//        Book createdBook = result.get();
//        assertNotNull(createdBook);
//        assertEquals("12 rules for life", createdBook.getTitle());
//        assertEquals("Jordan Peterson", createdBook.getAuthorName());
//        assertEquals("978-0345816023", createdBook.getIsbn());
//    }

//    @Test
//    void testCreateBook() throws DuplicateIsbnException {
//        Book createdBook = bookService.create(createBook("12 rules for life", "Jordan Peterson", 2018, "978-0345816023"));
//        assertNotNull(createdBook);
//        assertNotNull(createdBook.getId());
//        assertEquals("12 rules for life", createdBook.getTitle());
//        assertEquals("Jordan Peterson", createdBook.getAuthorName());
//        assertEquals("978-0345816023", createdBook.getIsbn());
//    }

//    @Test
//    void testCreateBookWithDuplicateISBNThrowsException() throws DuplicateIsbnException {
//        Book createdBook = bookService.create(createBook("12 rules for life", "Jordan Peterson", 2018, "978-0345816023"));
//        assertNotNull(createdBook);
//        assertThrows(DuplicateIsbnException.class, () -> {
//            bookService.create(createBook("Test title", "Test author", 2010, "978-0345816023"));
//        });
//    }

//    @Test
//    void testDeleteBookById() throws DuplicateIsbnException {
//        Book createdBook = bookService.create(createBook("12 rules for life", "Jordan Peterson", 2018, "978-0345816023"));
//
//        assertNotNull(createdBook);
//        assertNotNull(createdBook.getId());
//
//        bookService.deleteById(createdBook.getId());
//        List<Book> books = bookService.searchBooks("Jordan Peterson");
//
//        assertTrue(books.isEmpty());
//    }

    private Book createBook(String title, String authorName, int publicationYear, String isbn) {
        Book book = new Book();
        book.setTitle(title);
        book.setAuthorName(authorName);
        book.setIsbn(isbn);
        return book;
    }

    private void recreateIndex() {
        if (template.indexOps(Book.class).exists()) {
            template.indexOps(Book.class).delete();
            template.indexOps(Book.class).create();
        }
    }

    @AfterAll
    static void destroy() {
        elasticsearchContainer.stop();
    }
}
