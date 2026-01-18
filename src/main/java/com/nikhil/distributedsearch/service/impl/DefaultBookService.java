package com.nikhil.distributedsearch.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.FuzzyQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.MatchQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.SimpleQueryStringQuery;
import co.elastic.clients.elasticsearch.core.*;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.nikhil.distributedsearch.interceptor.TenantContext;
import com.nikhil.distributedsearch.model.Book;

import com.nikhil.distributedsearch.service.BookService;
import com.nikhil.distributedsearch.service.ElasticsearchClientProvider;
import com.nikhil.distributedsearch.exception.DuplicateIsbnException;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

@Service
public class DefaultBookService implements BookService {

    private final ElasticsearchClientProvider elasticsearchClientProvider;

    public DefaultBookService(ElasticsearchClientProvider elasticsearchClientProvider) {
        this.elasticsearchClientProvider = elasticsearchClientProvider;
    }

    @Cacheable(value = "booksCache")
    @Override
    public Optional<Book> getById(String id) {
        ElasticsearchClient client = elasticsearchClientProvider.getClient(TenantContext.getCurrentTenant());
        GetResponse<Book> response = null;
        try {
            response = client.get(g -> g
                            .index("books")
                            .id(id),
                    Book.class
            );
        } catch (IOException e) {}
        if(response.source()!=null) {
            return Optional.of(response.source());
        } else {
            return Optional.empty();
        }
    }

    @Override
    public Optional<Book> getByIsbn(String isbn)  {
        ElasticsearchClient client = elasticsearchClientProvider.getClient(TenantContext.getCurrentTenant());
        co.elastic.clients.elasticsearch._types.query_dsl.Query matchQuery = MatchQuery.of(m -> m
                .field("isbn")
                .query(isbn)
        )._toQuery();

        SearchRequest searchRequest = SearchRequest.of(s -> s
                .index("books")
                .query(matchQuery)
        );

        SearchResponse<Book> response = null;
        try {
            response = client.search(searchRequest, Book.class);
        } catch (IOException e) {}
        List<Hit<Book>> hits = response.hits().hits();

        if (!hits.isEmpty()) {
            for (Hit<Book> hit : hits) {
                Book book = hit.source();
                return Optional.ofNullable(book);
            }
        }
        return Optional.empty();
    }

    @Override
    public String create(Book book) throws DuplicateIsbnException {
        ElasticsearchClient client = elasticsearchClientProvider.getClient(TenantContext.getCurrentTenant());
        if (getByIsbn(book.getIsbn()).isEmpty()) {
            IndexResponse response;
            try {
                response = client.index(i -> i
                        .index("books")
                        .id(book.getId())
                        .document(book)
                );
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            return response.id();
        } else {
            throw new DuplicateIsbnException(String.format("The provided ISBN: %s already exists.", book.getIsbn()));
        }
    }

    @Override
    public void deleteAll() {
        ElasticsearchClient client = elasticsearchClientProvider.getClient(TenantContext.getCurrentTenant());
        // Create a match_all query
        Query matchAllQuery = new Query.Builder()
                .matchAll(m -> m)
                .build();

        // Create the DeleteByQuery request
        DeleteByQueryRequest request = DeleteByQueryRequest.of(d -> d
                .index("books")
                .query(matchAllQuery)
        );

        try {
            client.deleteByQuery(request);
        } catch (IOException e) {}
    }


    @Override
    public void deleteById(String id) {
        ElasticsearchClient client = elasticsearchClientProvider.getClient(TenantContext.getCurrentTenant());
        DeleteRequest request = DeleteRequest.of(d -> d
                .index("books")
                .id(id)
        );
        try {
            client.delete(request);
        } catch (IOException e) {}
    }

    public List<Book> searchBooks(String text) {
        ElasticsearchClient client = elasticsearchClientProvider.getClient(TenantContext.getCurrentTenant());
        Query simpleQueryStringQuery = SimpleQueryStringQuery.of(sq -> sq
                        .query(text)
                // If you don't specify fields, it searches all indexed fields by default.
                // You can optionally add .fields("*") for clarity.
        )._toQuery();

        SearchRequest searchRequest = SearchRequest.of(sr -> sr
                .index("books")
                .query(simpleQueryStringQuery)
        );

        SearchResponse<Book> response = null;
        List<Book> books = new ArrayList<>();

        try {
            response = client.search(searchRequest, Book.class);
        } catch (IOException e) {}
        List<Hit<Book>> hits = response.hits().hits();

        if (!hits.isEmpty()) {
            for (Hit<Book> hit : hits) {
                Book book = hit.source();
                books.add(book);
            }
        }
        return books;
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
