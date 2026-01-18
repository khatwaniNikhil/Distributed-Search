package com.nikhil.distributedsearch.data;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.DeleteByQueryRequest;
import com.nikhil.distributedsearch.model.Book;
import com.nikhil.distributedsearch.service.ElasticsearchClientProvider;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Arrays;

@Component
public class SeedDataLoader implements CommandLineRunner {

    private final ElasticsearchClientProvider elasticsearchClientProvider;

    public SeedDataLoader(ElasticsearchClientProvider elasticsearchClientProvider) {
        this.elasticsearchClientProvider = elasticsearchClientProvider;
    }

    @Override
    public void run(String... args) {
        for(String tenantId: Arrays.asList("tenant1", "tenant2")) {
            //clear(tenantId);
            init(tenantId);
        }
        System.out.println("Sample data initialized: 2 books saved.");
    }

    private void clear(String tenantId) {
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
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void init(String tenantId) {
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

            } else {
                client.index(i -> i
                        .index("books")
                        .id(book2.getId())
                        .document(book2)
                );
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}