package com.nikhil.distributedsearch.read.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregation;
import co.elastic.clients.elasticsearch._types.aggregations.TermsAggregation;
import co.elastic.clients.elasticsearch._types.query_dsl.*;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import com.nikhil.distributedsearch.common.dto.FacetsDTO;
import com.nikhil.distributedsearch.common.dto.FieldAttr;
import com.nikhil.distributedsearch.common.dto.SearchDTO;
import com.nikhil.distributedsearch.common.filter.TenantContext;
import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import com.nikhil.distributedsearch.read.service.BookFacetedSearchService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.apache.http.util.TextUtils.isEmpty;

@Service
public class BookFacetedSearchServiceImpl implements BookFacetedSearchService {
    private static final String FACET_GENRE_NAME = "agg_genre";
    private static final String FACET_RATINGS_NAME = "agg_ratings";
    private static final int GENRE_FACET_SIZE = 25;
    private static final int RATINGS_FACET_SIZE = 10;
    private static final int TITLE_BOOST = 10;
    private static final int AUTHOR_BOOST = 5;

    private final ElasticsearchClientProvider elasticsearchClientProvider;

    @Value("${es.indexName}")
    private String index;

    public BookFacetedSearchServiceImpl(ElasticsearchClientProvider elasticsearchClientProvider) {
        this.elasticsearchClientProvider = elasticsearchClientProvider;
    }

    public Map<String, List<FacetsDTO>> getFacets(SearchDTO searchDTO) throws IOException {
        Map<String, Aggregation> aggregations = createAggregations();
        SearchRequest searchRequest = buildSearchRequest(searchDTO, aggregations);

        String tenantId = TenantContext.getCurrentTenant();
        ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
        SearchResponse<Void> response = client.search(searchRequest, Void.class);
        
        return parseAggregations(response, List.of(FACET_GENRE_NAME, FACET_RATINGS_NAME));
    }

    private Map<String, Aggregation> createAggregations() {
        Map<String, Aggregation> aggregations = new HashMap<>();
        aggregations.put(FACET_GENRE_NAME, createTermsAggregation(FieldAttr.Book.GENRE_FIELD, GENRE_FACET_SIZE));
        aggregations.put(FACET_RATINGS_NAME, createTermsAggregation(FieldAttr.Book.RATINGS_FIELD, RATINGS_FACET_SIZE));
        return aggregations;
    }

    private Aggregation createTermsAggregation(String field, int size) {
        return new Aggregation.Builder()
                .terms(new TermsAggregation.Builder().field(field).size(size).build())
                .build();
    }

    private Map<String, List<FacetsDTO>> parseAggregations(SearchResponse<Void> response, List<String> aggNames) {
        Map<String, List<FacetsDTO>> facets = new HashMap<>();
        for (String name : aggNames) {
            var buckets = response.aggregations().get(name).sterms().buckets().array();
            var facetsList = buckets.stream()
                    .map(bucket -> new FacetsDTO(bucket.key().stringValue(), bucket.docCount()))
                    .collect(Collectors.toList());
            facets.put(name, facetsList);
        }
        return facets;
    }

    private SearchRequest buildSearchRequest(SearchDTO searchDTO, Map<String, Aggregation> aggregations) {
        return SearchRequest.of(s -> s
                .index(index)
                .size(0)  // Only need aggregations, not documents
                .query(buildQuery(searchDTO.getText(), searchDTO.getMapFilters(), searchDTO.isUseFuzzy()))
                .aggregations(aggregations)
        );
    }

    private Query buildQuery(String searchText, Map<String, List<String>> filters, boolean useFuzzy) {
        List<Query> filterQueries = buildFilterQueries(filters);
        
        if (isEmpty(searchText)) {
            // Match all with filters
            return Query.of(q -> q.bool(BoolQuery.of(bq -> bq
                    .must(Query.of(mq -> mq.matchAll(MatchAllQuery.of(ma -> ma))))
                    .filter(filterQueries)
            )));
        } else {
            // Multi-field search or fuzzy search with filters
            Query searchQuery = useFuzzy ? buildFuzzyQuery(searchText) : buildMultiMatchQuery(searchText);
            return Query.of(q -> q.bool(BoolQuery.of(bq -> bq
                    .must(searchQuery)
                    .filter(filterQueries)
            )));
        }
    }

    private List<Query> buildFilterQueries(Map<String, List<String>> filters) {
        List<Query> queries = new ArrayList<>();
        
        addFilterIfPresent(queries, filters.get("genres"), FieldAttr.Book.GENRE_FIELD);
        addFilterIfPresent(queries, filters.get("ratings"), FieldAttr.Book.RATINGS_FIELD);
        
        return queries;
    }

    private void addFilterIfPresent(List<Query> queries, List<String> values, String field) {
        if (values != null && !values.isEmpty()) {
            List<FieldValue> fieldValues = values.stream()
                    .map(FieldValue::of)
                    .collect(Collectors.toList());
            queries.add(createTermsQuery(field, fieldValues));
        }
    }

    private Query createTermsQuery(String field, List<FieldValue> values) {
        return Query.of(q -> q.terms(TermsQuery.of(tq -> tq
                .field(field)
                .terms(TermsQueryField.of(tf -> tf.value(values)))
        )));
    }

    private Query buildMultiMatchQuery(String searchText) {
        return Query.of(q -> q.multiMatch(MultiMatchQuery.of(m -> m
                .fields(
                        FieldAttr.Book.TITLE_FIELD + "^" + TITLE_BOOST,
                        FieldAttr.Book.AUTHOR_FIELD + "^" + AUTHOR_BOOST
                )
                .operator(Operator.Or)
                .query(searchText)
        )));
    }

    private Query buildFuzzyQuery(String searchText) {
        // Use the same fuzzy query logic as BookQueryServiceImpl for consistency
        // Combination of queries for better fuzzy matching:
        // 1. match_phrase_prefix for prefix matching (handles short queries like "a")
        // 2. match with fuzziness for typo tolerance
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
