package com.nikhil.distributedsearch.read.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.IndexRequest;
import co.elastic.clients.elasticsearch.indices.CreateIndexRequest;
import co.elastic.clients.elasticsearch.indices.DeleteIndexRequest;
import co.elastic.clients.elasticsearch.indices.ExistsRequest;
import co.elastic.clients.transport.endpoints.BooleanResponse;
import com.nikhil.distributedsearch.common.dto.FacetsDTO;
import com.nikhil.distributedsearch.common.dto.SearchDTO;
import com.nikhil.distributedsearch.common.filter.TenantContext;
import com.nikhil.distributedsearch.common.model.Book;
import com.nikhil.distributedsearch.common.model.Genre;
import com.nikhil.distributedsearch.common.model.Ratings;
import com.nikhil.distributedsearch.common.service.ElasticsearchClientProvider;
import com.nikhil.distributedsearch.read.service.BookFacetedSearchService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.elasticsearch.ElasticsearchContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestElasticsearchConfig.class)
public class BookFacetedSearchServiceIT {

    @Container
    static final ElasticsearchContainer elasticsearchContainer = new ElasticsearchContainer(
            DockerImageName.parse("docker.elastic.co/elasticsearch/elasticsearch:8.11.1"))
        .withEnv("xpack.security.enabled", "false")
        .withEnv("discovery.type", "single-node")
        .withEnv("ES_JAVA_OPTS", "-Xms512m -Xmx512m");

    @Autowired
    private BookFacetedSearchService bookFacetedSearchService;

    @Autowired
    private ElasticsearchClientProvider elasticsearchClientProvider;

    @DynamicPropertySource
    static void setProperties(DynamicPropertyRegistry registry) {
        String esUrl = "http://" + elasticsearchContainer.getHttpHostAddress();
        System.setProperty("test.es.url", esUrl);
        
        registry.add("es.cluster-one.uris", () -> esUrl);
        registry.add("es.cluster-two.uris", () -> esUrl);
    }

    @BeforeEach
    void setUp() throws Exception {
        TenantContext.setCurrentTenant("tenant1");
        
        ElasticsearchClient client = elasticsearchClientProvider.getClient("tenant1");
        BooleanResponse exists = client.indices().exists(ExistsRequest.of(e -> e.index("books")));
        
        if (!exists.value()) {
            client.indices().create(CreateIndexRequest.of(c -> c.index("books")));
        }
        
        // Add diverse test data for facet aggregation
        indexTestBook(client, "1", "Effective Java", "Joshua Bloch", "978-0134685991", Genre.FICTION, Ratings.THREE);
        indexTestBook(client, "2", "Clean Code", "Robert Martin", "978-0132350884", Genre.FICTION, Ratings.THREE);
        indexTestBook(client, "3", "Design Patterns", "Gang of Four", "978-0201633610", Genre.FICTION, Ratings.TWO);
        indexTestBook(client, "4", "The Hobbit", "J.R.R. Tolkien", "978-0547928227", Genre.SCIFI, Ratings.TWO);
        indexTestBook(client, "5", "1984", "George Orwell", "978-0451524935", Genre.SCIFI, Ratings.THREE);
        indexTestBook(client, "6", "The Great Gatsby", "F. Scott Fitzgerald", "978-0743273565", Genre.SCIFI, Ratings.TWO);
        indexTestBook(client, "7", "Sapiens", "Yuval Noah Harari", "978-0062316097", Genre.MYSTERY, Ratings.THREE);
        indexTestBook(client, "8", "Educated", "Tara Westover", "978-0399590504", Genre.MYSTERY, Ratings.THREE);
        indexTestBook(client, "9", "Becoming", "Michelle Obama", "978-1524763138", Genre.ROMANCE, Ratings.TWO);
        indexTestBook(client, "10", "The Art of War", "Sun Tzu", "978-1599869773", Genre.ROMANCE, Ratings.ONE);
        
        // Refresh index
        client.indices().refresh(r -> r.index("books"));
    }

    @AfterEach
    void tearDown() throws Exception {
        try {
            ElasticsearchClient client = elasticsearchClientProvider.getClient("tenant1");
            BooleanResponse exists = client.indices().exists(ExistsRequest.of(e -> e.index("books")));
            
            if (exists.value()) {
                client.indices().delete(DeleteIndexRequest.of(d -> d.index("books")));
            }
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    void testGetFacets_WithoutFilters_ShouldReturnAllFacets() throws IOException {
        // Given
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("");
        searchDTO.setGenres(new ArrayList<>());
        searchDTO.setRatings(new ArrayList<>());
        
        // When
        Map<String, List<FacetsDTO>> facets = bookFacetedSearchService.getFacets(searchDTO);
        
        // Then
        assertNotNull(facets);
        assertTrue(facets.containsKey("agg_genre"));
        assertTrue(facets.containsKey("agg_ratings"));
        
        List<FacetsDTO> genreFacets = facets.get("agg_genre");
        assertNotNull(genreFacets);
        assertFalse(genreFacets.isEmpty());
        
        // Verify genre counts
        FacetsDTO fictionFacet = findFacet(genreFacets, Genre.FICTION.name());
        assertNotNull(fictionFacet);
        assertEquals(3, fictionFacet.getQuantity());
        
        FacetsDTO scifiFacet = findFacet(genreFacets, Genre.SCIFI.name());
        assertNotNull(scifiFacet);
        assertEquals(3, scifiFacet.getQuantity());
        
        FacetsDTO mysteryFacet = findFacet(genreFacets, Genre.MYSTERY.name());
        assertNotNull(mysteryFacet);
        assertEquals(2, mysteryFacet.getQuantity());
        
        FacetsDTO romanceFacet = findFacet(genreFacets, Genre.ROMANCE.name());
        assertNotNull(romanceFacet);
        assertEquals(2, romanceFacet.getQuantity());
        
        // Verify rating counts
        // THREE: books 1, 2, 5, 7, 8 = 5 books
        // TWO: books 3, 4, 6, 9 = 4 books  
        // ONE: book 10 = 1 book
        List<FacetsDTO> ratingFacets = facets.get("agg_ratings");
        assertNotNull(ratingFacets);
        assertFalse(ratingFacets.isEmpty());
        
        FacetsDTO threeStarFacet = findFacet(ratingFacets, Ratings.THREE.name());
        assertNotNull(threeStarFacet);
        assertEquals(5, threeStarFacet.getQuantity());
        
        FacetsDTO twoStarFacet = findFacet(ratingFacets, Ratings.TWO.name());
        assertNotNull(twoStarFacet);
        assertEquals(4, twoStarFacet.getQuantity());
        
        FacetsDTO oneStarFacet = findFacet(ratingFacets, Ratings.ONE.name());
        assertNotNull(oneStarFacet);
        assertEquals(1, oneStarFacet.getQuantity());
    }

    @Test
    void testGetFacets_WithGenreFilter_ShouldReturnFilteredFacets() throws IOException {
        // Given
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("");
        searchDTO.setGenres(Arrays.asList(Genre.FICTION.name()));
        searchDTO.setRatings(new ArrayList<>());
        
        // When
        Map<String, List<FacetsDTO>> facets = bookFacetedSearchService.getFacets(searchDTO);
        
        // Then
        assertNotNull(facets);
        
        // When filtering by FICTION, only FICTION books should be counted
        List<FacetsDTO> genreFacets = facets.get("agg_genre");
        FacetsDTO fictionFacet = findFacet(genreFacets, Genre.FICTION.name());
        assertNotNull(fictionFacet);
        assertEquals(3, fictionFacet.getQuantity());
        
        // Ratings should reflect only FICTION books
        List<FacetsDTO> ratingFacets = facets.get("agg_ratings");
        FacetsDTO threeStarFacet = findFacet(ratingFacets, Ratings.THREE.name());
        assertNotNull(threeStarFacet);
        assertEquals(2, threeStarFacet.getQuantity()); // Only 2 FICTION books with THREE stars
        
        FacetsDTO twoStarFacet = findFacet(ratingFacets, Ratings.TWO.name());
        assertNotNull(twoStarFacet);
        assertEquals(1, twoStarFacet.getQuantity()); // Only 1 FICTION book with TWO stars
    }

    @Test
    void testGetFacets_WithRatingFilter_ShouldReturnFilteredFacets() throws IOException {
        // Given
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("");
        searchDTO.setGenres(new ArrayList<>());
        searchDTO.setRatings(Arrays.asList(Ratings.THREE.name()));
        
        // When
        Map<String, List<FacetsDTO>> facets = bookFacetedSearchService.getFacets(searchDTO);
        
        // Then
        assertNotNull(facets);
        
        // Ratings should only show THREE
        // Books with THREE rating: 1(FICTION), 2(FICTION), 5(SCIFI), 7(MYSTERY), 8(MYSTERY)
        List<FacetsDTO> ratingFacets = facets.get("agg_ratings");
        FacetsDTO threeStarFacet = findFacet(ratingFacets, Ratings.THREE.name());
        assertNotNull(threeStarFacet);
        assertEquals(5, threeStarFacet.getQuantity());
        
        // Genres should reflect only THREE-star books
        List<FacetsDTO> genreFacets = facets.get("agg_genre");
        FacetsDTO fictionFacet = findFacet(genreFacets, Genre.FICTION.name());
        assertNotNull(fictionFacet);
        assertEquals(2, fictionFacet.getQuantity());
        
        FacetsDTO scifiFacet = findFacet(genreFacets, Genre.SCIFI.name());
        assertNotNull(scifiFacet);
        assertEquals(1, scifiFacet.getQuantity());
        
        FacetsDTO mysteryFacet = findFacet(genreFacets, Genre.MYSTERY.name());
        assertNotNull(mysteryFacet);
        assertEquals(2, mysteryFacet.getQuantity());
    }

    @Test
    void testGetFacets_WithMultipleGenreFilters_ShouldReturnFilteredFacets() throws IOException {
        // Given
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("");
        searchDTO.setGenres(Arrays.asList(Genre.FICTION.name(), Genre.SCIFI.name()));
        searchDTO.setRatings(new ArrayList<>());
        
        // When
        Map<String, List<FacetsDTO>> facets = bookFacetedSearchService.getFacets(searchDTO);
        
        // Then
        assertNotNull(facets);
        
        List<FacetsDTO> genreFacets = facets.get("agg_genre");
        FacetsDTO fictionFacet = findFacet(genreFacets, Genre.FICTION.name());
        assertNotNull(fictionFacet);
        assertEquals(3, fictionFacet.getQuantity());
        
        FacetsDTO scifiFacet = findFacet(genreFacets, Genre.SCIFI.name());
        assertNotNull(scifiFacet);
        assertEquals(3, scifiFacet.getQuantity());
    }

    @Test
    void testGetFacets_WithTextSearch_ShouldReturnFacetsForMatchingBooks() throws IOException {
        // Given
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("Java");
        searchDTO.setGenres(new ArrayList<>());
        searchDTO.setRatings(new ArrayList<>());
        
        // When
        Map<String, List<FacetsDTO>> facets = bookFacetedSearchService.getFacets(searchDTO);
        
        // Then
        assertNotNull(facets);
        
        // Only "Effective Java" should match
        List<FacetsDTO> genreFacets = facets.get("agg_genre");
        FacetsDTO fictionFacet = findFacet(genreFacets, Genre.FICTION.name());
        assertNotNull(fictionFacet);
        assertEquals(1, fictionFacet.getQuantity());
        
        List<FacetsDTO> ratingFacets = facets.get("agg_ratings");
        FacetsDTO threeStarFacet = findFacet(ratingFacets, Ratings.THREE.name());
        assertNotNull(threeStarFacet);
        assertEquals(1, threeStarFacet.getQuantity());
    }

    @Test
    void testGetFacets_WithTextSearchAndFilters_ShouldReturnFilteredFacets() throws IOException {
        // Given
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("Code");
        searchDTO.setGenres(Arrays.asList(Genre.FICTION.name()));
        searchDTO.setRatings(new ArrayList<>());
        
        // When
        Map<String, List<FacetsDTO>> facets = bookFacetedSearchService.getFacets(searchDTO);
        
        // Then
        assertNotNull(facets);
        
        // "Clean Code" should match
        List<FacetsDTO> genreFacets = facets.get("agg_genre");
        FacetsDTO fictionFacet = findFacet(genreFacets, Genre.FICTION.name());
        assertNotNull(fictionFacet);
        assertEquals(1, fictionFacet.getQuantity());
        
        List<FacetsDTO> ratingFacets = facets.get("agg_ratings");
        FacetsDTO threeStarFacet = findFacet(ratingFacets, Ratings.THREE.name());
        assertNotNull(threeStarFacet);
        assertEquals(1, threeStarFacet.getQuantity());
    }

    @Test
    void testGetFacets_WithNoMatches_ShouldReturnEmptyFacets() throws IOException {
        // Given
        SearchDTO searchDTO = new SearchDTO();
        searchDTO.setText("NonExistentBook12345");
        searchDTO.setGenres(new ArrayList<>());
        searchDTO.setRatings(new ArrayList<>());
        
        // When
        Map<String, List<FacetsDTO>> facets = bookFacetedSearchService.getFacets(searchDTO);
        
        // Then
        assertNotNull(facets);
        assertTrue(facets.containsKey("agg_genre"));
        assertTrue(facets.containsKey("agg_ratings"));
        
        // Should return empty facet lists when no books match
        List<FacetsDTO> genreFacets = facets.get("agg_genre");
        assertTrue(genreFacets.isEmpty());
        
        List<FacetsDTO> ratingFacets = facets.get("agg_ratings");
        assertTrue(ratingFacets.isEmpty());
    }

    private FacetsDTO findFacet(List<FacetsDTO> facets, String name) {
        return facets.stream()
            .filter(f -> f.getName().equals(name))
            .findFirst()
            .orElse(null);
    }

    private void indexTestBook(ElasticsearchClient client, String id, String title, 
                               String author, String isbn, Genre genre, Ratings rating) throws IOException {
        Book book = new Book();
        book.setTitle(title);
        book.setAuthorName(author);
        book.setIsbn(isbn);
        book.setGenre(genre);
        book.setRatings(rating);
        
        client.index(IndexRequest.of(i -> i
            .index("books")
            .id(id)
            .document(book)
        ));
    }
}
