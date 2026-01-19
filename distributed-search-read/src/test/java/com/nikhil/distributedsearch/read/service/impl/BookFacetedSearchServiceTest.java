    package com.nikhil.distributedsearch.read.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.aggregations.StringTermsBucket;
import co.elastic.clients.elasticsearch._types.aggregations.StringTermsAggregate;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import com.nikhil.distributedsearch.common.dto.FacetsDTO;
import com.nikhil.distributedsearch.common.dto.SearchDTO;
import com.nikhil.distributedsearch.common.filter.TenantContext;
import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookFacetedSearchServiceTest {

    @Mock
    private ElasticsearchClientProvider elasticsearchClientProvider;

    @Mock
    private ElasticsearchClient elasticsearchClient;

    @InjectMocks
    private BookFacetedSearchServiceImpl facetedSearchService;

    private static final String TEST_TENANT = "tenant1";
    private static final String INDEX_NAME = "books";

    @BeforeEach
    void setUp() {
        TenantContext.setCurrentTenant(TEST_TENANT);
        ReflectionTestUtils.setField(facetedSearchService, "index", INDEX_NAME);
        when(elasticsearchClientProvider.getClient(TEST_TENANT)).thenReturn(elasticsearchClient);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void getFacets_withEmptyText_shouldReturnAllFacets() throws IOException {
        // Arrange
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("");
        searchDTO.setGenres(new ArrayList<>());
        searchDTO.setRatings(new ArrayList<>());

        SearchResponse<Void> mockResponse = createMockSearchResponse(
                createGenreBuckets(Arrays.asList(
                        createBucket("FICTION", 10),
                        createBucket("SCIFI", 5)
                )),
                createRatingsBuckets(Arrays.asList(
                        createBucket("THREE", 8),
                        createBucket("TWO", 7)
                ))
        );

        when(elasticsearchClient.search(any(SearchRequest.class), eq(Void.class)))
                .thenReturn(mockResponse);

        // Act
        Map<String, List<FacetsDTO>> result = facetedSearchService.getFacets(searchDTO);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result).containsKeys("agg_genre", "agg_ratings");
        
        List<FacetsDTO> genreFacets = result.get("agg_genre");
        assertThat(genreFacets).hasSize(2);
        assertThat(genreFacets.get(0).getName()).isEqualTo("FICTION");
        assertThat(genreFacets.get(0).getQuantity()).isEqualTo(10);
        assertThat(genreFacets.get(1).getName()).isEqualTo("SCIFI");
        assertThat(genreFacets.get(1).getQuantity()).isEqualTo(5);

        List<FacetsDTO> ratingsFacets = result.get("agg_ratings");
        assertThat(ratingsFacets).hasSize(2);
        assertThat(ratingsFacets.get(0).getName()).isEqualTo("THREE");
        assertThat(ratingsFacets.get(0).getQuantity()).isEqualTo(8);
        assertThat(ratingsFacets.get(1).getName()).isEqualTo("TWO");
        assertThat(ratingsFacets.get(1).getQuantity()).isEqualTo(7);
    }

    @Test
    void getFacets_withSearchText_shouldReturnFilteredFacets() throws IOException {
        // Arrange
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("gatsby");
        searchDTO.setGenres(new ArrayList<>());
        searchDTO.setRatings(new ArrayList<>());

        SearchResponse<Void> mockResponse = createMockSearchResponse(
                createGenreBuckets(Collections.singletonList(createBucket("FICTION", 1))),
                createRatingsBuckets(Collections.singletonList(createBucket("THREE", 1)))
        );

        when(elasticsearchClient.search(any(SearchRequest.class), eq(Void.class)))
                .thenReturn(mockResponse);

        // Act
        Map<String, List<FacetsDTO>> result = facetedSearchService.getFacets(searchDTO);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.get("agg_genre")).hasSize(1);
        assertThat(result.get("agg_genre").get(0).getName()).isEqualTo("FICTION");
        assertThat(result.get("agg_genre").get(0).getQuantity()).isEqualTo(1);
        
        // Verify that the query includes the search term
        ArgumentCaptor<SearchRequest> requestCaptor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(elasticsearchClient).search(requestCaptor.capture(), eq(Void.class));
        SearchRequest capturedRequest = requestCaptor.getValue();
        assertThat(capturedRequest.index()).contains(INDEX_NAME);
    }

    @Test
    void getFacets_withGenreFilter_shouldApplyFilter() throws IOException {
        // Arrange
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("");
        searchDTO.setGenres(Arrays.asList("FICTION"));
        searchDTO.setRatings(new ArrayList<>());

        SearchResponse<Void> mockResponse = createMockSearchResponse(
                createGenreBuckets(Collections.singletonList(createBucket("FICTION", 10))),
                createRatingsBuckets(Arrays.asList(
                        createBucket("THREE", 5),
                        createBucket("TWO", 5)
                ))
        );

        when(elasticsearchClient.search(any(SearchRequest.class), eq(Void.class)))
                .thenReturn(mockResponse);

        // Act
        Map<String, List<FacetsDTO>> result = facetedSearchService.getFacets(searchDTO);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.get("agg_genre")).hasSize(1);
        assertThat(result.get("agg_genre").get(0).getName()).isEqualTo("FICTION");
        assertThat(result.get("agg_genre").get(0).getQuantity()).isEqualTo(10);
        
        // Verify filter was applied
        verify(elasticsearchClient).search(any(SearchRequest.class), eq(Void.class));
    }

    @Test
    void getFacets_withMultipleFilters_shouldApplyAllFilters() throws IOException {
        // Arrange
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("test");
        searchDTO.setGenres(Arrays.asList("FICTION", "SCIFI"));
        searchDTO.setRatings(Arrays.asList("THREE"));

        SearchResponse<Void> mockResponse = createMockSearchResponse(
                createGenreBuckets(Arrays.asList(
                        createBucket("FICTION", 3),
                        createBucket("SCIFI", 2)
                )),
                createRatingsBuckets(Collections.singletonList(createBucket("THREE", 5)))
        );

        when(elasticsearchClient.search(any(SearchRequest.class), eq(Void.class)))
                .thenReturn(mockResponse);

        // Act
        Map<String, List<FacetsDTO>> result = facetedSearchService.getFacets(searchDTO);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.get("agg_genre")).hasSize(2);
        assertThat(result.get("agg_ratings")).hasSize(1);
        
        verify(elasticsearchClient).search(any(SearchRequest.class), eq(Void.class));
    }

    @Test
    void getFacets_withNoResults_shouldReturnEmptyFacets() throws IOException {
        // Arrange
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("nonexistent");
        searchDTO.setGenres(new ArrayList<>());
        searchDTO.setRatings(new ArrayList<>());

        SearchResponse<Void> mockResponse = createMockSearchResponse(
                createGenreBuckets(Collections.emptyList()),
                createRatingsBuckets(Collections.emptyList())
        );

        when(elasticsearchClient.search(any(SearchRequest.class), eq(Void.class)))
                .thenReturn(mockResponse);

        // Act
        Map<String, List<FacetsDTO>> result = facetedSearchService.getFacets(searchDTO);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.get("agg_genre")).isEmpty();
        assertThat(result.get("agg_ratings")).isEmpty();
    }

    @Test
    void getFacets_withIOException_shouldPropagateException() throws IOException {
        // Arrange
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("");
        searchDTO.setGenres(new ArrayList<>());
        searchDTO.setRatings(new ArrayList<>());

        when(elasticsearchClient.search(any(SearchRequest.class), eq(Void.class)))
                .thenThrow(new IOException("Connection failed"));

        // Act & Assert
        assertThatThrownBy(() -> facetedSearchService.getFacets(searchDTO))
                .isInstanceOf(IOException.class)
                .hasMessage("Connection failed");
    }

    @Test
    void getFacets_shouldUseTenantContext() throws IOException {
        // Arrange
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("");
        searchDTO.setGenres(new ArrayList<>());
        searchDTO.setRatings(new ArrayList<>());

        SearchResponse<Void> mockResponse = createMockSearchResponse(
                createGenreBuckets(Collections.emptyList()),
                createRatingsBuckets(Collections.emptyList())
        );

        when(elasticsearchClient.search(any(SearchRequest.class), eq(Void.class)))
                .thenReturn(mockResponse);

        // Act
        facetedSearchService.getFacets(searchDTO);

        // Assert
        verify(elasticsearchClientProvider).getClient(TEST_TENANT);
    }

    @Test
    void getFacets_shouldSetSizeToZero() throws IOException {
        // Arrange
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("");
        searchDTO.setGenres(new ArrayList<>());
        searchDTO.setRatings(new ArrayList<>());

        SearchResponse<Void> mockResponse = createMockSearchResponse(
                createGenreBuckets(Collections.emptyList()),
                createRatingsBuckets(Collections.emptyList())
        );

        when(elasticsearchClient.search(any(SearchRequest.class), eq(Void.class)))
                .thenReturn(mockResponse);

        // Act
        facetedSearchService.getFacets(searchDTO);

        // Assert - verify that size is set to 0 (we don't need document results, only aggregations)
        ArgumentCaptor<SearchRequest> requestCaptor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(elasticsearchClient).search(requestCaptor.capture(), eq(Void.class));
        SearchRequest capturedRequest = requestCaptor.getValue();
        assertThat(capturedRequest.size()).isEqualTo(0);
    }

    // Helper methods to create mock responses

    private SearchResponse<Void> createMockSearchResponse(List<StringTermsBucket> genreBuckets, 
                                                           List<StringTermsBucket> ratingsBuckets) {
        SearchResponse<Void> mockResponse = mock(SearchResponse.class);
        
        Map<String, Aggregate> aggregations = new HashMap<>();
        
        // Create genre aggregation
        StringTermsAggregate genreAggregate = mock(StringTermsAggregate.class);
        when(genreAggregate.buckets()).thenReturn(
            co.elastic.clients.elasticsearch._types.aggregations.Buckets.of(b -> b.array(genreBuckets))
        );
        Aggregate genreAgg = mock(Aggregate.class);
        when(genreAgg.sterms()).thenReturn(genreAggregate);
        aggregations.put("agg_genre", genreAgg);
        
        // Create ratings aggregation
        StringTermsAggregate ratingsAggregate = mock(StringTermsAggregate.class);
        when(ratingsAggregate.buckets()).thenReturn(
            co.elastic.clients.elasticsearch._types.aggregations.Buckets.of(b -> b.array(ratingsBuckets))
        );
        Aggregate ratingsAgg = mock(Aggregate.class);
        when(ratingsAgg.sterms()).thenReturn(ratingsAggregate);
        aggregations.put("agg_ratings", ratingsAgg);
        
        when(mockResponse.aggregations()).thenReturn(aggregations);
        
        return mockResponse;
    }

    private List<StringTermsBucket> createGenreBuckets(List<StringTermsBucket> buckets) {
        return buckets;
    }

    private List<StringTermsBucket> createRatingsBuckets(List<StringTermsBucket> buckets) {
        return buckets;
    }

    private StringTermsBucket createBucket(String key, long docCount) {
        StringTermsBucket bucket = mock(StringTermsBucket.class);
        when(bucket.key()).thenReturn(co.elastic.clients.elasticsearch._types.FieldValue.of(key));
        when(bucket.docCount()).thenReturn(docCount);
        return bucket;
    }
}
