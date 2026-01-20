package com.nikhil.distributedsearch.write.data;

import com.nikhil.distributedsearch.write.data.config.SeedDataConfig;
import com.nikhil.distributedsearch.write.data.model.SeedBook;
import com.nikhil.distributedsearch.write.data.provider.SeedDataProvider;
import com.nikhil.distributedsearch.write.data.provider.UnifiedSeedDataProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the refactored seed data loading system.
 * Demonstrates best practices without requiring Elasticsearch.
 */
class SeedDataServiceTest {

    @Test
    void testUnifiedProviderWithDefaultData() {
        // Given
        SeedDataProvider provider = new UnifiedSeedDataProvider(
            new DefaultResourceLoader(), 
            new ObjectMapper()
        );
        
        // When - supports default
        assertTrue(provider.supports("default"));
        assertTrue(provider.supports(null));
        
        List<SeedBook> books = provider.loadSeedBooks("tenant1");
        
        // Then
        assertNotNull(books);
        assertFalse(books.isEmpty());
        assertEquals(10, books.size());
        
        // Verify first book
        SeedBook firstBook = books.get(0);
        assertEquals("1", firstBook.getId());
        assertEquals("The Great Gatsby", firstBook.getTitle());
        assertEquals("F. Scott Fitzgerald", firstBook.getAuthorName());
        assertEquals("978-0743273565", firstBook.getIsbn());
        assertEquals("FICTION", firstBook.getGenre());
        assertEquals("THREE", firstBook.getRatings());
    }

    @Test
    void testUnifiedProviderSupportsMultipleDataSources() {
        // Given
        SeedDataProvider provider = new UnifiedSeedDataProvider(
            new DefaultResourceLoader(), 
            new ObjectMapper()
        );
        
        // Then - supports default
        assertTrue(provider.supports("default"));
        assertTrue(provider.supports(null));
        
        // And - supports JSON files
        assertTrue(provider.supports("classpath:seed-data/books.json"));
        assertTrue(provider.supports("file:/data/books.json"));
        assertTrue(provider.supports("custom-books.json"));
        
        // But - doesn't support other formats
        assertFalse(provider.supports("books.csv"));
        assertFalse(provider.supports("books.xml"));
    }

    @Test
    void testSeedDataConfigDefaultValues() {
        // Given
        SeedDataConfig config = new SeedDataConfig();
        
        // Then - Verify safe defaults
        assertFalse(config.isEnabled(), "Should be disabled by default");
        assertFalse(config.isClearExisting(), "Should not clear by default");
        assertTrue(config.isSkipIfExists(), "Should skip if exists by default");
        assertNotNull(config.getTenants());
        assertEquals(100, config.getBatchSize());
    }

    @Test
    void testSeedDataConfigCustomValues() {
        // Given
        SeedDataConfig config = new SeedDataConfig();
        
        // When
        config.setEnabled(true);
        config.setClearExisting(true);
        config.setSkipIfExists(false);
        config.setTenants(List.of("tenant1", "tenant2", "tenant3"));
        config.setBatchSize(500);
        config.setDataSource("classpath:custom-books.json");
        
        // Then
        assertTrue(config.isEnabled());
        assertTrue(config.isClearExisting());
        assertFalse(config.isSkipIfExists());
        assertEquals(3, config.getTenants().size());
        assertEquals(500, config.getBatchSize());
        assertEquals("classpath:custom-books.json", config.getDataSource());
    }

    @Test
    void testSeedBookCreation() {
        // Given
        String id = "1";
        String title = "Test Book";
        String author = "Test Author";
        String isbn = "978-1234567890";
        String genre = "FICTION";
        String rating = "THREE";
        
        // When
        SeedBook book = new SeedBook(id, title, author, isbn, genre, rating);
        
        // Then
        assertEquals(id, book.getId());
        assertEquals(title, book.getTitle());
        assertEquals(author, book.getAuthorName());
        assertEquals(isbn, book.getIsbn());
        assertEquals(genre, book.getGenre());
        assertEquals(rating, book.getRatings());
    }

    @Test
    void testSeedBookToString() {
        // Given
        SeedBook book = new SeedBook("1", "Test", "Author", "123", "FICTION", "THREE");
        
        // When
        String result = book.toString();
        
        // Then
        assertNotNull(result);
        assertTrue(result.contains("Test"));
        assertTrue(result.contains("Author"));
        assertTrue(result.contains("123"));
    }

    @Test
    void testUnifiedProviderDataIntegrity() {
        // Given
        SeedDataProvider provider = new UnifiedSeedDataProvider(
            new DefaultResourceLoader(), 
            new ObjectMapper()
        );
        provider.supports("default");
        
        // When
        List<SeedBook> books = provider.loadSeedBooks("tenant1");
        
        // Then
        assertNotNull(books);
        assertEquals(10, books.size());
        
        // Verify all books have required fields
        books.forEach(book -> {
            assertNotNull(book.getId());
            assertNotNull(book.getTitle());
            assertNotNull(book.getAuthorName());
            assertNotNull(book.getIsbn());
            assertNotNull(book.getGenre());
            assertNotNull(book.getRatings());
        });
    }
    
    @Test
    void testUnifiedProviderWithJsonFile() {
        // Given
        SeedDataProvider provider = new UnifiedSeedDataProvider(
            new DefaultResourceLoader(), 
            new ObjectMapper()
        );
        
        // When - load from JSON file
        provider.supports("classpath:seed-data/books.json");
        List<SeedBook> books = provider.loadSeedBooks("tenant1");
        
        // Then
        assertNotNull(books);
        assertEquals(10, books.size()); // books-tenant1.json has 10 books
    }
    
    @Test
    void testUnifiedProviderFallbackOnMissingFile() {
        // Given
        SeedDataProvider provider = new UnifiedSeedDataProvider(
            new DefaultResourceLoader(), 
            new ObjectMapper()
        );
        
        // When - try to load non-existent file
        provider.supports("classpath:non-existent-file.json");
        List<SeedBook> books = provider.loadSeedBooks("tenant999");  // Non-existent tenant
        
        // Then - returns empty list on error (safe behavior)
        assertNotNull(books);
        assertEquals(0, books.size()); // Empty list when file not found
    }
}
