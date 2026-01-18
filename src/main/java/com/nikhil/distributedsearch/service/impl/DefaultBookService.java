package com.nikhil.distributedsearch.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.FuzzyQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.MatchQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.SimpleQueryStringQuery;
import co.elastic.clients.elasticsearch.core.*;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.nikhil.distributedsearch.filter.TenantContext;
import com.nikhil.distributedsearch.model.Book;

import com.nikhil.distributedsearch.service.BookService;
import com.nikhil.distributedsearch.service.ElasticsearchClientProvider;
import com.nikhil.distributedsearch.exception.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

@Service
public class DefaultBookService implements BookService {

    private static final Logger log = LoggerFactory.getLogger(DefaultBookService.class);
    private final ElasticsearchClientProvider elasticsearchClientProvider;

    public DefaultBookService(ElasticsearchClientProvider elasticsearchClientProvider) {
        this.elasticsearchClientProvider = elasticsearchClientProvider;
    }

    @Cacheable(value = "booksCache")
    @Override
    public Optional<Book> getById(String id) {
        String tenantId = TenantContext.getCurrentTenant();
        log.debug("Retrieving book by id: {} for tenant: {}", id, tenantId);
        
        try {
            ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
            GetResponse<Book> response = client.get(g -> g
                            .index("books")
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
    public Optional<Book> getByIsbn(String isbn)  {
        String tenantId = TenantContext.getCurrentTenant();
        log.debug("Searching book by ISBN: {} for tenant: {}", isbn, tenantId);
        
        try {
            ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
            co.elastic.clients.elasticsearch._types.query_dsl.Query matchQuery = MatchQuery.of(m -> m
                    .field("isbn")
                    .query(isbn)
            )._toQuery();

            SearchRequest searchRequest = SearchRequest.of(s -> s
                    .index("books")
                    .query(matchQuery)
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
    public String create(Book book) throws DuplicateIsbnException {
        String tenantId = TenantContext.getCurrentTenant();
        log.info("Creating book with ISBN: {} for tenant: {}", book.getIsbn(), tenantId);
        
        if (getByIsbn(book.getIsbn()).isEmpty()) {
            try {
                ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
                IndexResponse response = client.index(i -> i
                        .index("books")
                        .id(book.getId())
                        .document(book)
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
                    .index("books")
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


    @Override
    public void deleteById(String id) {
        String tenantId = TenantContext.getCurrentTenant();
        log.info("Deleting book with id: {} for tenant: {}", id, tenantId);
        
        try {
            ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
            DeleteRequest request = DeleteRequest.of(d -> d
                    .index("books")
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

    public List<Book> searchBooks(String text) {
        String tenantId = TenantContext.getCurrentTenant();
        log.debug("Searching books with query: '{}' for tenant: {}", text, tenantId);
        
        try {
            ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
            Query simpleQueryStringQuery = SimpleQueryStringQuery.of(sq -> sq
                            .query(text)
                    // If you don't specify fields, it searches all indexed fields by default.
                    // You can optionally add .fields("*") for clarity.
            )._toQuery();

            SearchRequest searchRequest = SearchRequest.of(sr -> sr
                    .index("books")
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

    static Supplier<Query> createSupplier(String approximateProductName){
        Supplier<Query> supplier = () ->
                Query.of(q->q.fuzzy(createFuzzyQuery(approximateProductName)));
        return supplier;
    }

    static FuzzyQuery createFuzzyQuery(String approximateProductName){
        FuzzyQuery.Builder fuzzyQuery = new FuzzyQuery.Builder();
        return fuzzyQuery.field("title").value(approximateProductName).build();
    }

    public SearchResponse<Book> fuzzySearch(String approximateBookTitle) throws IOException {
        ElasticsearchClient client = elasticsearchClientProvider.getClient(TenantContext.getCurrentTenant());
        Supplier<co.elastic.clients.elasticsearch._types.query_dsl.Query> supplier = createSupplier(approximateBookTitle);

        SearchResponse<Book> response = client.search(s->s.index("books").query(supplier.get()), Book.class);

        return response;
    }
}
