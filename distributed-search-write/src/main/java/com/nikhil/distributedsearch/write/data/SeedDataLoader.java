package com.nikhil.distributedsearch.write.data;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.DeleteByQueryRequest;
import com.nikhil.distributedsearch.common.model.Book;
import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Arrays;

@Component
public class SeedDataLoader implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedDataLoader.class);
    private final ElasticsearchClientProvider elasticsearchClientProvider;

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
                .index("books")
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
            // Create and save sample data
            Book book1 = new Book();
            book1.setId("1");
            book1.setTitle("12 rules for life");
            book1.setAuthorName("Jordan Peterson");
            book1.setIsbn("978-0345816023");

            Book book2 = new Book();
            book2.setId("2");
            book2.setTitle("Secret");
            book2.setAuthorName("Rhonda Byrne");
            book2.setIsbn("978-1582701707");

            ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);

            if(tenantId.equals("tenant1")) {
                client.index(i -> i
                        .index("books")
                        .id(book1.getId())
                        .document(book1)
                );
                log.debug("Created book '{}' for tenant: {}", book1.getTitle(), tenantId);

            } else {
                client.index(i -> i
                        .index("books")
                        .id(book2.getId())
                        .document(book2)
                );
                log.debug("Created book '{}' for tenant: {}", book2.getTitle(), tenantId);
            }
        } catch (IOException e) {
            log.error("Failed to create sample books for tenant: {}. Error: {}", 
                     tenantId, e.getMessage(), e);
            throw new RuntimeException("Failed to initialize sample data for tenant: " + tenantId, e);
        }
    }
}
