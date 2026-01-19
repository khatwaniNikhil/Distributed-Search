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

//            Book book5 = new Book();
//            book5.setId("5");
//            book5.setTenantId(tenantId);
//            book5.setTitle("Foundation");
//            book5.setAuthorName("Isaac Asimov");
//            book5.setIsbn("978-0553293357");
//            book5.setRatings(Ratings.THREE);
//            book5.setGenre(Genre.SCIFI);
//
//            Book book6 = new Book();
//            book6.setId("6");
//            book6.setTenantId(tenantId);
//            book6.setTitle("Neuromancer");
//            book6.setAuthorName("William Gibson");
//            book6.setIsbn("978-0441569595");
//            book6.setRatings(Ratings.TWO);
//            book6.setGenre(Genre.SCIFI);
//
//            Book book7 = new Book();
//            book7.setId("7");
//            book7.setTenantId(tenantId);
//            book7.setTitle("The Martian");
//            book7.setAuthorName("Andy Weir");
//            book7.setIsbn("978-0553418026");
//            book7.setRatings(Ratings.THREE);
//            book7.setGenre(Genre.SCIFI);
//
//            Book book8 = new Book();
//            book8.setId("8");
//            book8.setTenantId(tenantId);
//            book8.setTitle("Murder on the Orient Express");
//            book8.setAuthorName("Agatha Christie");
//            book8.setIsbn("978-0062693662");
//            book8.setRatings(Ratings.THREE);
//            book8.setGenre(Genre.MYSTERY);
//
//            Book book9 = new Book();
//            book9.setId("9");
//            book9.setTenantId(tenantId);
//            book9.setTitle("The Da Vinci Code");
//            book9.setAuthorName("Dan Brown");
//            book9.setIsbn("978-0307474278");
//            book9.setRatings(Ratings.TWO);
//            book9.setGenre(Genre.MYSTERY);
//
//            Book book10 = new Book();
//            book10.setId("10");
//            book10.setTenantId(tenantId);
//            book10.setTitle("Gone Girl");
//            book10.setAuthorName("Gillian Flynn");
//            book10.setIsbn("978-0307588371");
//            book10.setRatings(Ratings.THREE);
//            book10.setGenre(Genre.MYSTERY);
//
//            Book book11 = new Book();
//            book11.setId("11");
//            book11.setTenantId(tenantId);
//            book11.setTitle("Sherlock Holmes Complete");
//            book11.setAuthorName("Arthur Conan Doyle");
//            book11.setIsbn("978-0553328257");
//            book11.setRatings(Ratings.THREE);
//            book11.setGenre(Genre.MYSTERY);
//
//            Book book12 = new Book();
//            book12.setId("12");
//            book12.setTenantId(tenantId);
//            book12.setTitle("Pride and Prejudice");
//            book12.setAuthorName("Jane Austen");
//            book12.setIsbn("978-0141439518");
//            book12.setRatings(Ratings.THREE);
//            book12.setGenre(Genre.ROMANCE);
//
//            Book book13 = new Book();
//            book13.setId("13");
//            book13.setTenantId(tenantId);
//            book13.setTitle("The Notebook");
//            book13.setAuthorName("Nicholas Sparks");
//            book13.setIsbn("978-0446605236");
//            book13.setRatings(Ratings.TWO);
//            book13.setGenre(Genre.ROMANCE);
//
//            Book book14 = new Book();
//            book14.setId("14");
//            book14.setTenantId(tenantId);
//            book14.setTitle("Outlander");
//            book14.setAuthorName("Diana Gabaldon");
//            book14.setIsbn("978-0385319959");
//            book14.setRatings(Ratings.THREE);
//            book14.setGenre(Genre.ROMANCE);
//
//            Book book15 = new Book();
//            book15.setId("15");
//            book15.setTenantId(tenantId);
//            book15.setTitle("Me Before You");
//            book15.setAuthorName("Jojo Moyes");
//            book15.setIsbn("978-0143124542");
//            book15.setRatings(Ratings.TWO);
//            book15.setGenre(Genre.ROMANCE);
//
//            Book book16 = new Book();
//            book16.setId("16");
//            book16.setTenantId(tenantId);
//            book16.setTitle("The Catcher in the Rye");
//            book16.setAuthorName("J.D. Salinger");
//            book16.setIsbn("978-0316769174");
//            book16.setRatings(Ratings.TWO);
//            book16.setGenre(Genre.FICTION);
//
//            Book book17 = new Book();
//            book17.setId("17");
//            book17.setTenantId(tenantId);
//            book17.setTitle("Ender's Game");
//            book17.setAuthorName("Orson Scott Card");
//            book17.setIsbn("978-0812550702");
//            book17.setRatings(Ratings.THREE);
//            book17.setGenre(Genre.SCIFI);
//
//            Book book18 = new Book();
//            book18.setId("18");
//            book18.setTenantId(tenantId);
//            book18.setTitle("Big Little Lies");
//            book18.setAuthorName("Liane Moriarty");
//            book18.setIsbn("978-0399167065");
//            book18.setRatings(Ratings.TWO);
//            book18.setGenre(Genre.MYSTERY);
//
//            Book book19 = new Book();
//            book19.setId("19");
//            book19.setTenantId(tenantId);
//            book19.setTitle("The Fault in Our Stars");
//            book19.setAuthorName("John Green");
//            book19.setIsbn("978-0142424179");
//            book19.setRatings(Ratings.THREE);
//            book19.setGenre(Genre.ROMANCE);
//
//            Book book20 = new Book();
//            book20.setId("20");
//            book20.setTenantId(tenantId);
//            book20.setTitle("Animal Farm");
//            book20.setAuthorName("George Orwell");
//            book20.setIsbn("978-0451526342");
//            book20.setRatings(Ratings.THREE);
//            book20.setGenre(Genre.FICTION);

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
