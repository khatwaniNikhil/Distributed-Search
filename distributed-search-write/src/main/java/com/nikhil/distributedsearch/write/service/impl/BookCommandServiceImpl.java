package com.nikhil.distributedsearch.write.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.DeleteByQueryRequest;
import co.elastic.clients.elasticsearch.core.DeleteByQueryResponse;
import co.elastic.clients.elasticsearch.core.DeleteRequest;
import co.elastic.clients.elasticsearch.core.DeleteResponse;
import co.elastic.clients.elasticsearch.core.IndexResponse;
import com.nikhil.distributedsearch.common.filter.TenantContext;
import com.nikhil.distributedsearch.common.model.Book;
import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import com.nikhil.distributedsearch.write.exception.BookCreationException;
import com.nikhil.distributedsearch.write.exception.BookDeletionException;
import com.nikhil.distributedsearch.write.exception.DuplicateIsbnException;
import com.nikhil.distributedsearch.common.service.BookIsbnCheckService;
import com.nikhil.distributedsearch.write.service.BookCommandService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;

/**
 * Implementation of BookCommandService for write/command operations.
 */
@Service
public class BookCommandServiceImpl implements BookCommandService {

    private static final Logger log = LoggerFactory.getLogger(BookCommandServiceImpl.class);
    private final ElasticsearchClientProvider elasticsearchClientProvider;
    private final BookIsbnCheckService bookIsbnCheckService;

    @Value("${es.indexName}")
    private String index;

    public BookCommandServiceImpl(ElasticsearchClientProvider elasticsearchClientProvider,
                                  BookIsbnCheckService bookIsbnCheckService) {
        this.elasticsearchClientProvider = elasticsearchClientProvider;
        this.bookIsbnCheckService = bookIsbnCheckService;
    }

    @Override
    public String create(Book book) throws DuplicateIsbnException {
        String tenantId = TenantContext.getCurrentTenant();
        log.info("Creating book with ISBN: {} for tenant: {}", book.getIsbn(), tenantId);
        
        // Check for duplicate ISBN
        if (bookIsbnCheckService.getByIsbn(book.getIsbn()).isEmpty()) {
            try {
                ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
                IndexResponse response = client.index(i -> i
                        .index(index)
                        .id(book.getId())
                        .document(book)
                        .refresh(co.elastic.clients.elasticsearch._types.Refresh.True)
                );
                
                log.info("Successfully created book with id: {} for tenant: {}", response.id(), tenantId);
                return response.id();
                
            } catch (IOException e) {
                log.error("Failed to create book with ISBN: {} for tenant: {}. Error: {}", 
                          book.getIsbn(), tenantId, e.getMessage(), e);
                throw new BookCreationException(
                    String.format("Failed to create book with ISBN: %s", book.getIsbn()), e);
            }
        } else {
            log.warn("Attempted to create duplicate book with ISBN: {} for tenant: {}", 
                     book.getIsbn(), tenantId);
            throw new DuplicateIsbnException(
                String.format("The provided ISBN: %s already exists.", book.getIsbn()));
        }
    }

    @Override
    public void deleteById(String id) {
        String tenantId = TenantContext.getCurrentTenant();
        log.info("Deleting book with id: {} for tenant: {}", id, tenantId);
        
        try {
            ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
            DeleteRequest request = DeleteRequest.of(d -> d
                    .index(index)
                    .id(id)
            );
            
            DeleteResponse response = client.delete(request);
            
            if (response.result().jsonValue().equals("deleted")) {
                log.info("Successfully deleted book with id: {} for tenant: {}", id, tenantId);
            } else {
                log.warn("Delete operation returned result: {} for book id: {} and tenant: {}", 
                         response.result(), id, tenantId);
            }
            
        } catch (IOException e) {
            log.error("Failed to delete book with id: {} for tenant: {}. Error: {}", 
                      id, tenantId, e.getMessage(), e);
            throw new BookDeletionException(
                String.format("Failed to delete book with id: %s", id), e);
        }
    }

    @Override
    public void deleteAll() {
        String tenantId = TenantContext.getCurrentTenant();
        log.info("Deleting all books for tenant: {}", tenantId);
        
        try {
            ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
            // Create a match_all query
            Query matchAllQuery = new Query.Builder()
                    .matchAll(m -> m)
                    .build();

            // Create the DeleteByQuery request
            DeleteByQueryRequest request = DeleteByQueryRequest.of(d -> d
                    .index(index)
                    .query(matchAllQuery)
            );

            DeleteByQueryResponse response = client.deleteByQuery(request);
            log.info("Successfully deleted {} books for tenant: {}", 
                     response.deleted(), tenantId);
                     
        } catch (IOException e) {
            log.error("Failed to delete all books for tenant: {}. Error: {}", 
                      tenantId, e.getMessage(), e);
            throw new BookDeletionException(
                "Failed to delete all books", e);
        }
    }
}
