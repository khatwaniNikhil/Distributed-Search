package com.nikhil.distributedsearch.write.data.provider;

import com.nikhil.distributedsearch.write.data.model.SeedBook;

import java.util.List;

/**
 * Interface for seed data providers.
 * Allows different implementations (JSON, CSV, Database, etc.)
 */
public interface SeedDataProvider {
    
    /**
     * Load seed books from the data source
     * 
     * @param tenantId Tenant identifier for loading tenant-specific data
     * @return List of seed books
     */
    List<SeedBook> loadSeedBooks(String tenantId);
    
    /**
     * Check if this provider supports the given data source
     * 
     * @param dataSource Data source path or identifier
     * @return true if supported, false otherwise
     */
    boolean supports(String dataSource);
}
