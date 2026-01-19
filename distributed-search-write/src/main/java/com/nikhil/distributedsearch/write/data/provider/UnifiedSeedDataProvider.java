package com.nikhil.distributedsearch.write.data.provider;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nikhil.distributedsearch.write.data.model.SeedBook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;

/**
 * Unified seed data provider that handles both default in-memory data and external JSON files.
 * 
 * <p>This provider supports multiple data sources:</p>
 * <ul>
 *   <li><b>default</b> or <b>null</b>: Uses built-in in-memory sample data</li>
 *   <li><b>*.json</b>: Loads from JSON file (classpath or filesystem)</li>
 * </ul>
 * 
 * <p>Examples:</p>
 * <pre>
 * seed-data.data-source=default                           # In-memory data
 * seed-data.data-source=classpath:seed-data/books.json    # Classpath JSON
 * seed-data.data-source=file:/data/books.json             # Filesystem JSON
 * </pre>
 * 
 * <p>This unified approach eliminates redundancy while maintaining flexibility.</p>
 */
@Component
public class UnifiedSeedDataProvider implements SeedDataProvider {

    private static final Logger log = LoggerFactory.getLogger(UnifiedSeedDataProvider.class);

    private final ResourceLoader resourceLoader;
    private final ObjectMapper objectMapper;
    private String dataSource;

    public UnifiedSeedDataProvider(ResourceLoader resourceLoader, ObjectMapper objectMapper) {
        this.resourceLoader = resourceLoader;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<SeedBook> loadSeedBooks() {
        // If data source is default/null, use in-memory data
        if (isDefaultDataSource()) {
            return loadDefaultData();
        }
        
        // Otherwise, load from JSON file
        return loadFromJsonFile();
    }

    @Override
    public boolean supports(String dataSource) {
        this.dataSource = dataSource;
        
        // Supports default (null or "default") and JSON files
        return isDefaultDataSource() || isJsonFile();
    }

    /**
     * Check if the data source is the default in-memory provider
     */
    private boolean isDefaultDataSource() {
        return dataSource == null || dataSource.equals("default");
    }

    /**
     * Check if the data source is a JSON file
     */
    private boolean isJsonFile() {
        return dataSource != null && dataSource.endsWith(".json");
    }

    /**
     * Load default in-memory seed data
     */
    private List<SeedBook> loadDefaultData() {
        log.info("Loading default seed data from in-memory store");
        
        return Arrays.asList(
            new SeedBook("1", "The Great Gatsby", "F. Scott Fitzgerald", "978-0743273565", "FICTION", "THREE"),
            new SeedBook("2", "1984", "George Orwell", "978-0452284234", "FICTION", "THREE"),
            new SeedBook("3", "To Kill a Mockingbird", "Harper Lee", "978-0061120084", "FICTION", "THREE"),
            new SeedBook("4", "Dune", "Frank Herbert", "978-0441172719", "SCIFI", "THREE"),
            new SeedBook("5", "The Hobbit", "J.R.R. Tolkien", "978-0547928227", "FICTION", "THREE"),
            new SeedBook("6", "Foundation", "Isaac Asimov", "978-0553293357", "SCIFI", "THREE"),
            new SeedBook("7", "Neuromancer", "William Gibson", "978-0441569595", "SCIFI", "TWO"),
            new SeedBook("8", "The Martian", "Andy Weir", "978-0553418026", "SCIFI", "THREE"),
            new SeedBook("9", "Pride and Prejudice", "Jane Austen", "978-0141439518", "ROMANCE", "THREE"),
            new SeedBook("10", "The Da Vinci Code", "Dan Brown", "978-0307474278", "MYSTERY", "TWO")
        );
    }

    /**
     * Load seed data from JSON file
     */
    private List<SeedBook> loadFromJsonFile() {
        try {
            log.info("Loading seed data from JSON file: {}", dataSource);
            
            Resource resource = resourceLoader.getResource(dataSource);
            
            if (!resource.exists()) {
                log.warn("Seed data file not found: {}. Falling back to default data.", dataSource);
                return loadDefaultData();
            }

            try (InputStream inputStream = resource.getInputStream()) {
                List<SeedBook> books = objectMapper.readValue(
                    inputStream, 
                    new TypeReference<List<SeedBook>>() {}
                );
                
                log.info("Successfully loaded {} books from JSON file", books.size());
                return books;
            }
            
        } catch (IOException e) {
            log.error("Failed to load seed data from JSON file: {}. Falling back to default data. Error: {}", 
                     dataSource, e.getMessage(), e);
            return loadDefaultData();
        }
    }
}
