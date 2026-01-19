package com.nikhil.distributedsearch.write.data;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.DeleteByQueryRequest;
import com.nikhil.distributedsearch.common.model.Book;
import com.nikhil.distributedsearch.common.model.Genre;
import com.nikhil.distributedsearch.common.model.Ratings;
import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Arrays;

@Component
public class SeedDataLoader implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedDataLoader.class);
    private final ElasticsearchClientProvider elasticsearchClientProvider;

    @Value("${es.indexName}")
    private String index;

    public SeedDataLoader(ElasticsearchClientProvider elasticsearchClientProvider) {
        this.elasticsearchClientProvider = elasticsearchClientProvider;
    }

    @Override
    public void run(String... args) {
        log.info("Starting seed data initialization...");
        
        for(String tenantId: Arrays.asList("tenant1", "tenant2")) {
            try {
                //clear(tenantId);
                init(tenantId);
                log.info("Successfully initialized sample data for tenant: {}", tenantId);
            } catch (Exception e) {
                log.error("Failed to initialize sample data for tenant: {}. Error: {}", 
                         tenantId, e.getMessage(), e);
            }
        }
        
        log.info("Seed data initialization completed");
    }

    private void clear(String tenantId) {
        log.debug("Clearing existing data for tenant: {}", tenantId);
        
        // Clear existing data for fresh samples on each run
        Query matchAllQuery = new Query.Builder()
                .matchAll(m -> m)
                .build();

        // Create the DeleteByQuery request
        DeleteByQueryRequest request = DeleteByQueryRequest.of(d -> d
                .index(index)
                .query(matchAllQuery)
        );
        ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
        try {
            client.deleteByQuery(request);
            log.debug("Cleared existing data for tenant: {}", tenantId);
        } catch (IOException e) {
            log.error("Failed to clear data for tenant: {}. Error: {}", 
                     tenantId, e.getMessage(), e);
            throw new RuntimeException("Failed to clear data for tenant: " + tenantId, e);
        }
    }

    private void init(String tenantId) {
        log.debug("Creating sample books for tenant: {}", tenantId);
        
        try {
            // Create and save sample data with diverse genres and ratings
            Book book1 = new Book();
            book1.setId("1");
            book1.setTenantId(tenantId);
            book1.setTitle("The Great Gatsby");
            book1.setAuthorName("F. Scott Fitzgerald");
            book1.setIsbn("978-0743273565");
            book1.setRatings(Ratings.THREE);
            book1.setGenre(Genre.FICTION);

            Book book2 = new Book();
            book2.setId("2");
            book2.setTenantId(tenantId);
            book2.setTitle("1984");
            book2.setAuthorName("George Orwell");
            book2.setIsbn("978-0452284234");
            book2.setRatings(Ratings.THREE);
            book2.setGenre(Genre.FICTION);

            Book book3 = new Book();
            book3.setId("3");
            book3.setTenantId(tenantId);
            book3.setTitle("To Kill a Mockingbird");
            book3.setAuthorName("Harper Lee");
            book3.setIsbn("978-0061120084");
            book3.setRatings(Ratings.THREE);
            book3.setGenre(Genre.FICTION);

            Book book4 = new Book();
            book4.setId("4");
            book4.setTenantId(tenantId);
            book4.setTitle("Dune");
            book4.setAuthorName("Frank Herbert");
            book4.setIsbn("978-0441172719");
            book4.setRatings(Ratings.THREE);
            book4.setGenre(Genre.SCIFI);

            ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);

            if(tenantId.equals("tenant1")) {
                client.index(i -> i
                        .index(index)
                        .id(book1.getId())
                        .document(book1)
                );
                log.debug("Created book '{}' for tenant: {}", book1.getTitle(), tenantId);

                client.index(i -> i
                        .index(index)
                        .id(book2.getId())
                        .document(book2)
                );
                log.debug("Created book '{}' for tenant: {}", book2.getTitle(), tenantId);

            } else {
                client.index(i -> i
                        .index(index)
                        .id(book3.getId())
                        .document(book3)
                );
                log.debug("Created book '{}' for tenant: {}", book3.getTitle(), tenantId);

                client.index(i -> i
                        .index(index)
                        .id(book4.getId())
                        .document(book4)
                );
                log.debug("Created book '{}' for tenant: {}", book4.getTitle(), tenantId);
            }
        } catch (IOException e) {
            log.error("Failed to create sample books for tenant: {}. Error: {}", 
                     tenantId, e.getMessage(), e);
            throw new RuntimeException("Failed to initialize sample data for tenant: " + tenantId, e);
        }
    }
}
