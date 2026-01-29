package com.nikhil.distributedsearch.read.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.IndexRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.indices.CreateIndexRequest;
import co.elastic.clients.elasticsearch.indices.DeleteIndexRequest;
import co.elastic.clients.elasticsearch.indices.ExistsRequest;
import co.elastic.clients.transport.endpoints.BooleanResponse;
import com.nikhil.distributedsearch.common.filter.TenantContext;
import com.nikhil.distributedsearch.common.model.Book;
import com.nikhil.distributedsearch.common.model.Genre;
import com.nikhil.distributedsearch.common.model.Ratings;
import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import com.nikhil.distributedsearch.read.service.BookQueryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.elasticsearch.ElasticsearchContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestElasticsearchConfig.class)
public class BookQueryServiceIT {

    @Container
    static final ElasticsearchContainer elasticsearchContainer = new ElasticsearchContainer(
            DockerImageName.parse("docker.elastic.co/elasticsearch/elasticsearch:8.11.1"))
        .withEnv("xpack.security.enabled", "false")
        .withEnv("discovery.type", "single-node")
        .withEnv("ES_JAVA_OPTS", "-Xms512m -Xmx512m");

    @Autowired
    private BookQueryService bookQueryService;

    @Autowired
    private ElasticsearchClientProvider elasticsearchClientProvider;

    @DynamicPropertySource
    static void setProperties(DynamicPropertyRegistry registry) {
        // Configure both tenant clusters to use the same test container
        String esUrl = "http://" + elasticsearchContainer.getHttpHostAddress();
        
        // Set system property for TestElasticsearchConfig to use
        System.setProperty("test.es.url", esUrl);
        
        registry.add("es.cluster-one.uris", () -> esUrl);
        registry.add("es.cluster-two.uris", () -> esUrl);
    }

    @BeforeEach
    void setUp() throws Exception {
        // Set tenant context for tests
        TenantContext.setCurrentTenant("tenant1");
        
        // Create the books index if it doesn't exist
        ElasticsearchClient client = elasticsearchClientProvider.getClient("tenant1");
        BooleanResponse exists = client.indices().exists(ExistsRequest.of(e -> e.index("books")));
        
        if (!exists.value()) {
            client.indices().create(CreateIndexRequest.of(c -> c.index("books")));
        }
        
        // Add test data
        indexTestBook(client, "1", "Effective Java", "Joshua Bloch", "978-0134685991", Genre.FICTION, Ratings.THREE);
        indexTestBook(client, "2", "Clean Code", "Robert Martin", "978-0132350884", Genre.SCIFI, Ratings.THREE);
        indexTestBook(client, "3", "The Hobbit", "J.R.R. Tolkien", "978-0547928227", Genre.FICTION, Ratings.TWO);
        indexTestBook(client, "4", "1984", "George Orwell", "978-0451524935", Genre.FICTION, Ratings.THREE);
        indexTestBook(client, "5", "Introduction to Algorithms", "Thomas Cormen", "978-0262033848", Genre.MYSTERY, Ratings.TWO);
        
        // Refresh index to make documents searchable
        client.indices().refresh(r -> r.index("books"));
    }

    @AfterEach
    void tearDown() throws Exception {
        try {
            ElasticsearchClient client = elasticsearchClientProvider.getClient("tenant1");
            BooleanResponse exists = client.indices().exists(ExistsRequest.of(e -> e.index("books")));
            
            if (exists.value()) {
                client.indices().delete(DeleteIndexRequest.of(d -> d.index("books")));
            }
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    void testGetById_ExistingBook_ShouldReturnBook() throws IOException {
        // When
        Optional<Book> result = bookQueryService.getById("1");
        
        // Then
        assertTrue(result.isPresent());
        assertEquals("Effective Java", result.get().getTitle());
        assertEquals("Joshua Bloch", result.get().getAuthorName());
    }

    @Test
    void testGetById_NonExistingBook_ShouldReturnEmpty() throws IOException {
        // When
        Optional<Book> result = bookQueryService.getById("999");
        
        // Then
        assertFalse(result.isPresent());
    }

//    @Test
//    void testSearchBooks_ByTitle_ShouldReturnMatchingBooks() {
//        // When
//        List<Book> results = bookQueryService.searchBooksWithHighlights("Java", List.of(), List.of());
//
//        // Then
//        assertNotNull(results);
//        assertFalse(results.isEmpty());
//        assertTrue(results.stream().anyMatch(b -> b.getTitle().contains("Java")));
//    }

//    @Test
//    void testSearchBooks_ByAuthor_ShouldReturnMatchingBooks() {
//        // When
//        List<Book> results = bookQueryService.searchBooksWithHighlights("Tolkien", List.of(), List.of());
//
//        // Then
//        assertNotNull(results);
//        assertEquals(1, results.size());
//        assertEquals("The Hobbit", results.get(0).getTitle());
//    }

//    @Test
//    void testSearchBooks_WithGenreFilter_ShouldReturnFilteredBooks() throws IOException {
//        // When
//        List<Book> results = bookQueryService.searchBooksWithHighlights("",
//            Arrays.asList(Genre.FICTION.name()),
//            null);
//
//        // Then
//        assertNotNull(results);
//        assertEquals(3, results.size());
//        assertTrue(results.stream().allMatch(b -> b.getGenre() == Genre.FICTION));
//    }

//    @Test
//    void testSearchBooks_WithRatingFilter_ShouldReturnFilteredBooks() throws IOException {
//        // When
//        List<Book> results = bookQueryService.searchBooksWithHighlights("",
//            null,
//            Arrays.asList(Ratings.THREE.name()));
//
//        // Then
//        assertNotNull(results);
//        assertEquals(3, results.size());
//        assertTrue(results.stream().allMatch(b -> b.getRatings() == Ratings.THREE));
//    }

//    @Test
//    void testSearchBooks_WithMultipleFilters_ShouldReturnFilteredBooks() throws IOException {
//        // When
//        List<Book> results = bookQueryService.searchBooksWithHighlights("",
//            Arrays.asList(Genre.FICTION.name()),
//            Arrays.asList(Ratings.THREE.name()));
//
//        // Then
//        assertNotNull(results);
//        assertEquals(2, results.size());
//        assertTrue(results.stream().allMatch(b ->
//            b.getGenre() == Genre.FICTION && b.getRatings() == Ratings.THREE));
//    }

//    @Test
//    void testSearchBooks_WithTextAndFilters_ShouldReturnFilteredBooks() {
//        // When
//        List<Book> results = bookQueryService.searchBooksWithHighlights("Java",
//            Arrays.asList(Genre.FICTION.name()),
//            Arrays.asList(Ratings.THREE.name()));
//
//        // Then
//        assertNotNull(results);
//        assertEquals(1, results.size());
//        assertEquals("Effective Java", results.get(0).getTitle());
//    }

    @Test
    void testFuzzySearch_WithTypo_ShouldReturnMatchingBooks() throws IOException {
        // When - searching with a typo "Jave" instead of "Java"
        SearchResponse<Book> response = bookQueryService.fuzzySearch("Jave", List.of(), List.of());
        
        // Then
        assertNotNull(response);
        assertFalse(response.hits().hits().isEmpty());
        assertTrue(response.hits().hits().stream()
            .anyMatch(hit -> hit.source().getTitle().contains("Java")));
    }

    @Test
    void testFuzzySearch_WithFilters_ShouldReturnFilteredBooks() throws IOException {
        // When
        SearchResponse<Book> response = bookQueryService.fuzzySearch("Code", 
            Arrays.asList(Genre.SCIFI.name()), 
            Arrays.asList(Ratings.THREE.name()));
        
        // Then
        assertNotNull(response);
        assertFalse(response.hits().hits().isEmpty());
        assertTrue(response.hits().hits().stream()
            .allMatch(hit -> hit.source().getGenre() == Genre.SCIFI));
    }

//    @Test
//    void testSearchBooks_EmptyQuery_ShouldReturnAllBooks() throws IOException {
//        // When
//        List<Book> results = bookQueryService.searchBooksWithHighlights("", List.of(), List.of());
//
//        // Then
//        assertNotNull(results);
//        assertEquals(5, results.size());
//    }

    @Test
    void testGetByIsbn_ExistingIsbn_ShouldReturnBook() {
        // When
        Optional<Book> result = bookQueryService.getByIsbn("978-0134685991");
        
        // Then
        assertTrue(result.isPresent());
        assertEquals("Effective Java", result.get().getTitle());
    }

    @Test
    void testGetByIsbn_NonExistingIsbn_ShouldReturnEmpty() {
        // When
        Optional<Book> result = bookQueryService.getByIsbn("978-9999999999");
        
        // Then
        assertFalse(result.isPresent());
    }

    private void indexTestBook(ElasticsearchClient client, String id, String title, 
                               String author, String isbn, Genre genre, Ratings rating) throws IOException {
        Book book = new Book();
        book.setTitle(title);
        book.setAuthorName(author);
        book.setIsbn(isbn);
        book.setGenre(genre);
        book.setRatings(rating);
        
        client.index(IndexRequest.of(i -> i
            .index("books")
            .id(id)
            .document(book)
        ));
    }
}
