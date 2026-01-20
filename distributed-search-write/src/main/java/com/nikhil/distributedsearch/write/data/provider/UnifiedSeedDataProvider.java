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
    public List<SeedBook> loadSeedBooks(String tenantId) {
        // load from JSON file
        return loadFromJsonFile(tenantId);
    }

    @Override
    public boolean supports(String dataSource) {
        // Store the dataSource for use in other methods
        this.dataSource = dataSource;
        
        // Supports JSON files, default, or null
        return dataSource == null || 
               "default".equals(dataSource) || 
               (dataSource.endsWith(".json"));
    }

    /**
     * Check if the data source is a JSON file
     */
    private boolean isJsonFile() {
        return dataSource != null && dataSource.endsWith(".json");
    }


    /**
     * Load seed data from JSON file (tenant-specific)
     */
    private List<SeedBook> loadFromJsonFile(String tenantId) {
        try {
            // Generate tenant-specific file path
            String tenantSpecificDataSource = getTenantSpecificDataSource(tenantId);
            
            log.info("Loading seed data from JSON file: {} for tenant: {}", tenantSpecificDataSource, tenantId);
            
            Resource resource = resourceLoader.getResource(tenantSpecificDataSource);

            try (InputStream inputStream = resource.getInputStream()) {
                List<SeedBook> books = objectMapper.readValue(
                    inputStream, 
                    new TypeReference<List<SeedBook>>() {}
                );
                
                log.info("Successfully loaded {} books from JSON file for tenant: {}", books.size(), tenantId);
                return books;
            }
            
        } catch (IOException e) {
            log.error("Failed to load seed data from JSON file for tenant: {}. Error: {}", 
                     tenantId, e.getMessage(), e);
            return List.of();
        }
    }
    
    /**
     * Generate tenant-specific data source path
     * E.g., "classpath:seed-data/books.json" becomes "classpath:seed-data/books-tenant1.json"
     */
    private String getTenantSpecificDataSource(String tenantId) {
        // Handle default or null dataSource
        if (dataSource == null || "default".equals(dataSource)) {
            return "classpath:seed-data/books-" + tenantId + ".json";
        }
        
        if (dataSource.endsWith(".json")) {
            return dataSource.replace(".json", "-" + tenantId + ".json");
        }
        return dataSource;
    }
}
