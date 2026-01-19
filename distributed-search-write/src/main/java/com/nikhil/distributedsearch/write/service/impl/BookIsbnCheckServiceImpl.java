package com.nikhil.distributedsearch.write.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TermQuery;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.nikhil.distributedsearch.common.filter.TenantContext;
import com.nikhil.distributedsearch.common.model.Book;
import com.nikhil.distributedsearch.common.service.BookIsbnCheckService;
import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import com.nikhil.distributedsearch.common.exception.SearchOperationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Implementation of BookIsbnCheckService for write operations.
 * Checks if a book with given ISBN already exists.
 */
@Service
public class BookIsbnCheckServiceImpl implements BookIsbnCheckService {

    private static final Logger log = LoggerFactory.getLogger(BookIsbnCheckServiceImpl.class);
    private final ElasticsearchClientProvider elasticsearchClientProvider;

    @Value("${es.indexName}")
    private String index;

    public BookIsbnCheckServiceImpl(ElasticsearchClientProvider elasticsearchClientProvider) {
        this.elasticsearchClientProvider = elasticsearchClientProvider;
    }

    @Override
    public Optional<Book> getByIsbn(String isbn) {
        String tenantId = TenantContext.getCurrentTenant();
        log.info("Checking book by ISBN: {} for tenant: {}", isbn, tenantId);
        
        try {
            ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
            
            // Use isbn.keyword for exact match on text fields
            Query termQuery = TermQuery.of(t -> t
                    .field("isbn.keyword")
                    .value(isbn)
            )._toQuery();

            SearchRequest searchRequest = SearchRequest.of(s -> s
                    .index(index)
                    .query(termQuery)
            );

            SearchResponse<Book> response = client.search(searchRequest, Book.class);
            List<Hit<Book>> hits = response.hits().hits();

            if (!hits.isEmpty()) {
                for (Hit<Book> hit : hits) {
                    Book book = hit.source();
                    log.info("Found existing book with ISBN: {} for tenant: {}", isbn, tenantId);
                    return Optional.ofNullable(book);
                }
            }
            log.info("No book found with ISBN: {} for tenant: {}", isbn, tenantId);
            return Optional.empty();
        } catch (IOException e) {
            log.error("Failed to check book by ISBN: {} for tenant: {}. Error: {}", 
                      isbn, tenantId, e.getMessage(), e);
            throw new SearchOperationException(
                String.format("Failed to check book by ISBN: %s", isbn), e);
        }
    }
}
