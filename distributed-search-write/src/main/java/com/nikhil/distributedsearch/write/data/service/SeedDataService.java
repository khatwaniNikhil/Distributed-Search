package com.nikhil.distributedsearch.write.data.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.BulkResponse;
import co.elastic.clients.elasticsearch.core.DeleteByQueryRequest;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.bulk.BulkOperation;
import com.nikhil.distributedsearch.common.model.Book;
import com.nikhil.distributedsearch.common.model.Genre;
import com.nikhil.distributedsearch.common.model.Ratings;
import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import com.nikhil.distributedsearch.write.data.config.SeedDataConfig;
import com.nikhil.distributedsearch.write.data.model.SeedBook;
import com.nikhil.distributedsearch.write.data.provider.SeedDataProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Service for loading seed data into Elasticsearch.
 * Handles bulk operations and multi-tenant data loading.
 */
@Service
public class SeedDataService {

    private static final Logger log = LoggerFactory.getLogger(SeedDataService.class);

    private final ElasticsearchClientProvider clientProvider;
    private final SeedDataConfig config;
    private final List<SeedDataProvider> dataProviders;

    @Value("${es.indexName}")
    private String indexName;

    public SeedDataService(
            ElasticsearchClientProvider clientProvider,
            SeedDataConfig config,
            List<SeedDataProvider> dataProviders) {
        this.clientProvider = clientProvider;
        this.config = config;
        this.dataProviders = dataProviders;
    }

    /**
     * Load seed data for a specific tenant
     *
     * @param tenantId Tenant identifier
     * @return Number of documents loaded
     */
    public int loadSeedDataForTenant(String tenantId) {
        log.info("Loading seed data for tenant: {}", tenantId);

        try {
            // Check if data already exists
            if (config.isSkipIfExists() && hasExistingData(tenantId)) {
                log.info("Seed data already exists for tenant: {}. Skipping.", tenantId);
                return 0;
            }

            // Clear existing data if configured
            if (config.isClearExisting()) {
                clearExistingData(tenantId);
            }

            // Load seed books from provider (tenant-specific)
            List<SeedBook> seedBooks = loadSeedBooks(tenantId);
            
            if (seedBooks.isEmpty()) {
                log.warn("No seed books found to load for tenant: {}", tenantId);
                return 0;
            }

            // Convert to domain models and bulk index
            List<Book> books = convertToBooks(seedBooks, tenantId);
            int loaded = bulkIndexBooks(tenantId, books);

            log.info("Successfully loaded {} books for tenant: {}", loaded, tenantId);
            return loaded;

        } catch (Exception e) {
            log.error("Failed to load seed data for tenant: {}. Error: {}", tenantId, e.getMessage(), e);
            throw new SeedDataLoadException("Failed to load seed data for tenant: " + tenantId, e);
        }
    }

    /**
     * Load seed data for all configured tenants
     *
     * @return Total number of documents loaded across all tenants
     */
    public int loadSeedDataForAllTenants() {
        log.info("Loading seed data for all configured tenants: {}", config.getTenants());
        
        int totalLoaded = 0;
        List<String> failedTenants = new ArrayList<>();

        for (String tenantId : config.getTenants()) {
            try {
                int loaded = loadSeedDataForTenant(tenantId);
                totalLoaded += loaded;
            } catch (Exception e) {
                log.error("Failed to load seed data for tenant: {}", tenantId, e);
                failedTenants.add(tenantId);
            }
        }

        if (!failedTenants.isEmpty()) {
            log.warn("Failed to load seed data for tenants: {}", failedTenants);
        }

        log.info("Total seed data loaded: {} documents across {} tenants", 
                totalLoaded, config.getTenants().size() - failedTenants.size());
        
        return totalLoaded;
    }

    /**
     * Check if tenant already has data in the index
     */
    private boolean hasExistingData(String tenantId) throws IOException {
        ElasticsearchClient client = clientProvider.getClient(tenantId);
        
        // Check if index exists first
        boolean indexExists = client.indices().exists(e -> e.index(indexName)).value();
        
        if (!indexExists) {
            log.debug("Index {} does not exist for tenant: {}. No existing data.", indexName, tenantId);
            return false;
        }
        
        SearchRequest request = SearchRequest.of(s -> s
                .index(indexName)
                .size(0) // We only care about count
                .query(q -> q.matchAll(m -> m))
        );

        SearchResponse<Book> response = client.search(request, Book.class);
        long count = response.hits().total().value();
        
        log.debug("Found {} existing documents for tenant: {}", count, tenantId);
        return count > 0;
    }

    /**
     * Clear all existing data for a tenant
     */
    private void clearExistingData(String tenantId) throws IOException {
        log.info("Clearing existing data for tenant: {}", tenantId);

        ElasticsearchClient client = clientProvider.getClient(tenantId);
        
        // Check if index exists before attempting to clear
        boolean indexExists = client.indices().exists(e -> e.index(indexName)).value();
        
        if (!indexExists) {
            log.info("Index {} does not exist for tenant: {}. Nothing to clear.", indexName, tenantId);
            return;
        }
        
        Query matchAllQuery = Query.of(q -> q.matchAll(m -> m));
        
        DeleteByQueryRequest request = DeleteByQueryRequest.of(d -> d
                .index(indexName)
                .query(matchAllQuery)
        );

        client.deleteByQuery(request);
        log.info("Cleared existing data for tenant: {}", tenantId);
    }

    /**
     * Load seed books from configured data provider (tenant-specific)
     */
    private List<SeedBook> loadSeedBooks(String tenantId) {
        String dataSource = config.getDataSource();
        
        for (SeedDataProvider provider : dataProviders) {
            if (provider.supports(dataSource)) {
                log.debug("Using provider {} for data source: {} and tenant: {}", 
                         provider.getClass().getSimpleName(), dataSource, tenantId);
                return provider.loadSeedBooks(tenantId);
            }
        }

        throw new SeedDataLoadException("No provider found for data source: " + dataSource);
    }

    /**
     * Convert seed books to domain Book objects
     */
    private List<Book> convertToBooks(List<SeedBook> seedBooks, String tenantId) {
        List<Book> books = new ArrayList<>();
        
        for (SeedBook seedBook : seedBooks) {
            try {
                Book book = new Book();
                book.setId(seedBook.getId());
                book.setTenantId(tenantId);
                book.setTitle(seedBook.getTitle());
                book.setAuthorName(seedBook.getAuthorName());
                book.setIsbn(seedBook.getIsbn());
                book.setGenre(Genre.valueOf(seedBook.getGenre()));
                book.setRatings(Ratings.valueOf(seedBook.getRatings()));
                books.add(book);
            } catch (Exception e) {
                log.warn("Failed to convert seed book to domain model: {}. Skipping. Error: {}", 
                        seedBook, e.getMessage());
            }
        }
        
        return books;
    }

    /**
     * Bulk index books into Elasticsearch
     */
    private int bulkIndexBooks(String tenantId, List<Book> books) throws IOException {
        if (books.isEmpty()) {
            return 0;
        }

        ElasticsearchClient client = clientProvider.getClient(tenantId);
        int totalIndexed = 0;

        // Process in batches
        for (int i = 0; i < books.size(); i += config.getBatchSize()) {
            int endIndex = Math.min(i + config.getBatchSize(), books.size());
            List<Book> batch = books.subList(i, endIndex);
            
            totalIndexed += indexBatch(client, batch);
        }

        return totalIndexed;
    }

    /**
     * Index a batch of books
     */
    private int indexBatch(ElasticsearchClient client, List<Book> books) throws IOException {
        BulkRequest.Builder bulkBuilder = new BulkRequest.Builder();

        for (Book book : books) {
            bulkBuilder.operations(op -> op
                    .index(idx -> idx
                            .index(indexName)
                            .id(book.getId())
                            .document(book)
                    )
            );
        }

        BulkResponse response = client.bulk(bulkBuilder.build());

        if (response.errors()) {
            log.warn("Bulk indexing had errors for {} items", 
                    response.items().stream().filter(item -> item.error() != null).count());
        }

        int successCount = (int) response.items().stream()
                .filter(item -> item.error() == null)
                .count();

        log.debug("Indexed batch of {} books, {} successful", books.size(), successCount);
        return successCount;
    }

    /**
     * Custom exception for seed data loading errors
     */
    public static class SeedDataLoadException extends RuntimeException {
        public SeedDataLoadException(String message) {
            super(message);
        }

        public SeedDataLoadException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
