package com.nikhil.distributedsearch.read.service.impl;

import static org.apache.http.util.TextUtils.isEmpty;

import co.elastic.clients.elasticsearch.core.SearchRequest.Builder;
import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldSort;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOptions;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregation;
import co.elastic.clients.elasticsearch._types.aggregations.TermsAggregation;
import co.elastic.clients.elasticsearch._types.query_dsl.*;
import co.elastic.clients.elasticsearch._types.query_dsl.TermQuery;
import co.elastic.clients.elasticsearch.core.GetResponse;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.nikhil.distributedsearch.common.dto.FacetsDTO;
import com.nikhil.distributedsearch.common.dto.FieldAttr;
import com.nikhil.distributedsearch.common.dto.SearchDTO;
import com.nikhil.distributedsearch.common.filter.TenantContext;
import com.nikhil.distributedsearch.common.model.Book;
import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import com.nikhil.distributedsearch.read.exception.BookRetrievalException;
import com.nikhil.distributedsearch.common.exception.SearchOperationException;
import com.nikhil.distributedsearch.read.service.BookQueryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Implementation of BookQueryService for read/query operations.
 */
@Service
public class BookQueryServiceImpl implements BookQueryService {

    private static final Logger log = LoggerFactory.getLogger(BookQueryServiceImpl.class);

    private final ElasticsearchClientProvider elasticsearchClientProvider;

    @Value("${es.indexName}")
    private String index;

    public BookQueryServiceImpl(ElasticsearchClientProvider elasticsearchClientProvider) {
        this.elasticsearchClientProvider = elasticsearchClientProvider;
    }

    @Cacheable(value = "booksCache", keyGenerator = "tenantAwareKeyGenerator")
    @Override
    public Optional<Book> getById(String id) {
        String tenantId = TenantContext.getCurrentTenant();
        log.debug("Retrieving book by id: {} for tenant: {}", id, tenantId);
        
        try {
            ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
            GetResponse<Book> response = client.get(g -> g
                            .index(index)
                            .id(id),
                    Book.class
            );
            
            if (response.found() && response.source() != null) {
                log.debug("Successfully retrieved book with id: {} for tenant: {}", id, tenantId);
                return Optional.of(response.source());
            } else {
                log.debug("Book not found with id: {} for tenant: {}", id, tenantId);
                return Optional.empty();
            }
        } catch (IOException e) {
            log.error("Failed to retrieve book with id: {} for tenant: {}. Error: {}", 
                      id, tenantId, e.getMessage(), e);
            throw new BookRetrievalException(
                String.format("Failed to retrieve book with id: %s", id), e);
        }
    }

    @Override
    public Optional<Book> getByIsbn(String isbn) {
        String tenantId = TenantContext.getCurrentTenant();
        log.debug("Searching book by ISBN: {} for tenant: {}", isbn, tenantId);
        
        try {
            ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
            Query termQuery = TermQuery.of(t -> t
                    .field("isbn")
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
                    log.debug("Found book with ISBN: {} for tenant: {}", isbn, tenantId);
                    return Optional.ofNullable(book);
                }
            }
            log.debug("No book found with ISBN: {} for tenant: {}", isbn, tenantId);
            return Optional.empty();
        } catch (IOException e) {
            log.error("Failed to search book by ISBN: {} for tenant: {}. Error: {}", 
                      isbn, tenantId, e.getMessage(), e);
            throw new SearchOperationException(
                String.format("Failed to search book by ISBN: %s", isbn), e);
        }
    }

    @Override
    public List<Book> searchBooks(String text) {
        String tenantId = TenantContext.getCurrentTenant();
        log.debug("Searching books with query: '{}' for tenant: {}", text, tenantId);
        
        try {
            ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
            Query simpleQueryStringQuery = SimpleQueryStringQuery.of(sq -> sq
                            .query(text)
            )._toQuery();

            SearchRequest searchRequest = SearchRequest.of(sr -> sr
                    .index(index)
                    .query(simpleQueryStringQuery)
            );

            SearchResponse<Book> response = client.search(searchRequest, Book.class);
            List<Hit<Book>> hits = response.hits().hits();

            List<Book> books = new ArrayList<>();
            if (!hits.isEmpty()) {
                for (Hit<Book> hit : hits) {
                    Book book = hit.source();
                    books.add(book);
                }
            }
            
            log.debug("Found {} books for query: '{}' in tenant: {}", books.size(), text, tenantId);
            return books;
            
        } catch (IOException e) {
            log.error("Failed to search books with query: '{}' for tenant: {}. Error: {}", 
                      text, tenantId, e.getMessage(), e);
            throw new SearchOperationException(
                String.format("Failed to search books with query: %s", text), e);
        }
    }

    @Override
    public SearchResponse<Book> fuzzySearch(String approximateBookTitle) throws IOException {
        String tenantId = TenantContext.getCurrentTenant();
        log.debug("Fuzzy searching books with title: '{}' for tenant: {}", approximateBookTitle, tenantId);
        
        ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
        Query query = createFuzzySearchQuery(approximateBookTitle);

        SearchResponse<Book> response = client.search(s -> s
                .index(index)
                .query(query), 
            Book.class);

        return response;
    }

    private static Query createFuzzySearchQuery(String searchText) {
        // Use a combination of queries for better fuzzy matching:
        // 1. match_phrase_prefix for prefix matching (handles short queries like "Th")
        // 2. match with fuzziness for typo tolerance on longer queries
        // 3. wildcard for partial word matching
        
        return Query.of(q -> q.bool(b -> b
            .should(s -> s.matchPhrasePrefix(m -> m
                .field("title")
                .query(searchText)
                .maxExpansions(10)
            ))
            .should(s -> s.match(m -> m
                .field("title")
                .query(searchText)
                .fuzziness("AUTO")
            ))
            .should(s -> s.wildcard(w -> w
                .field("title")
                .value("*" + searchText.toLowerCase() + "*")
                .caseInsensitive(true)
            ))
            .minimumShouldMatch("1")
        ));
    }
}
