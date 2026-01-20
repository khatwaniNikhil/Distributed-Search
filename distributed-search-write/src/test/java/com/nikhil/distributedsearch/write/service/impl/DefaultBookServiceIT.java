package com.nikhil.distributedsearch.write.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.indices.CreateIndexRequest;
import co.elastic.clients.elasticsearch.indices.DeleteIndexRequest;
import co.elastic.clients.elasticsearch.indices.ExistsRequest;
import co.elastic.clients.transport.endpoints.BooleanResponse;
import com.nikhil.distributedsearch.common.filter.TenantContext;
import com.nikhil.distributedsearch.common.model.Book;
import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import com.nikhil.distributedsearch.write.data.SeedDataLoader;
import com.nikhil.distributedsearch.write.exception.DuplicateIsbnException;
import com.nikhil.distributedsearch.write.service.BookCommandService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.elasticsearch.ElasticsearchContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;


@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestElasticsearchConfig.class)
public class DefaultBookServiceIT {

    @Container
    static final ElasticsearchContainer elasticsearchContainer = new ElasticsearchContainer(
            DockerImageName.parse("docker.elastic.co/elasticsearch/elasticsearch:8.11.1"))
        .withEnv("xpack.security.enabled", "false")
        .withEnv("discovery.type", "single-node")
        .withEnv("ES_JAVA_OPTS", "-Xms512m -Xmx512m");

    @Autowired
    private BookCommandService bookService;

    @Autowired
    private ElasticsearchClientProvider elasticsearchClientProvider;

    @MockBean
    private SeedDataLoader seedDataLoader; // Mock to prevent seed data loading during tests

    @DynamicPropertySource
    static void setProperties(DynamicPropertyRegistry registry) {
        // Configure both tenant clusters to use the same test container
        // Add http:// prefix to make it a valid URI
        String esUrl = "http://" + elasticsearchContainer.getHttpHostAddress();
        
        // Set system property for TestElasticsearchConfig to use
        System.setProperty("test.es.url", esUrl);
        
        registry.add("es.cluster-one.uris", () -> esUrl);
        registry.add("es.cluster-two.uris", () -> esUrl);
    }

    @BeforeEach
    void setUpEachTest() throws Exception {
        // Set tenant context for tests (required for multi-tenant operations)
        TenantContext.setCurrentTenant("tenant1");
        
        // Create the books index if it doesn't exist
        ElasticsearchClient client = elasticsearchClientProvider.getClient("tenant1");
        BooleanResponse exists = client.indices().exists(ExistsRequest.of(e -> e.index("books")));
        
        if (!exists.value()) {
            client.indices().create(CreateIndexRequest.of(c -> c.index("books")));
        }
    }

    @AfterEach
    void cleanupTenantContext() throws Exception {
        // Delete all documents from the index after each test
        try {
            ElasticsearchClient client = elasticsearchClientProvider.getClient("tenant1");
            BooleanResponse exists = client.indices().exists(ExistsRequest.of(e -> e.index("books")));
            
            if (exists.value()) {
                // Delete and recreate the index to ensure clean state
                client.indices().delete(DeleteIndexRequest.of(d -> d.index("books")));
            }
        } finally {
            // Clear tenant context after each test
            TenantContext.clear();
        }
    }

    @Test
    void testCreateBook() throws DuplicateIsbnException {
        String bookId = bookService.create(createBook("12 rules for life", "Jordan Peterson", 2018, "978-1111111111"));
        assertNotNull(bookId);
        assertFalse(bookId.isEmpty());
    }

    @Test
    void testCreateBookWithDuplicateISBNThrowsException() throws DuplicateIsbnException, InterruptedException, IOException {
        String bookId = bookService.create(createBook("First book", "Author One", 2020, "978-2222222222"));
        assertNotNull(bookId);
        
        // Refresh the index to make the document immediately searchable
        ElasticsearchClient client = elasticsearchClientProvider.getClient("tenant1");
        client.indices().refresh(r -> r.index("books"));
        
        // Now the duplicate check should work
        assertThrows(DuplicateIsbnException.class, () -> {
            bookService.create(createBook("Second book", "Author Two", 2021, "978-2222222222"));
        });
    }

    @Test
    void testDeleteBookById() throws DuplicateIsbnException {
        String createdBookId = bookService.create(createBook("Book to delete", "Test Author", 2022, "978-3333333333"));

        assertNotNull(createdBookId);
        assertFalse(createdBookId.isEmpty());

        // Delete should not throw exception
        bookService.deleteById(createdBookId);


    }

    private Book createBook(String title, String authorName, int publicationYear, String isbn) {
        Book book = new Book();
        book.setTitle(title);
        book.setAuthorName(authorName);
        book.setIsbn(isbn);
        return book;
    }
}
