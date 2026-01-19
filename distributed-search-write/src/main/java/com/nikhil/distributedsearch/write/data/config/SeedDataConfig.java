package com.nikhil.distributedsearch.write.data.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration properties for seed data loading.
 * Allows external configuration via application properties.
 */
@Configuration
@ConfigurationProperties(prefix = "seed-data")
public class SeedDataConfig {

    /**
     * Enable or disable seed data loading on application startup
     */
    private boolean enabled = false;

    /**
     * Clear existing data before loading seed data
     */
    private boolean clearExisting = false;

    /**
     * List of tenant IDs to load seed data for
     */
    private List<String> tenants = new ArrayList<>();

    /**
     * Path to seed data file (JSON, CSV, etc.)
     */
    private String dataSource = "classpath:seed-data/books.json";

    /**
     * Bulk operation size for Elasticsearch
     */
    private int batchSize = 100;

    /**
     * Skip seed loading if data already exists
     */
    private boolean skipIfExists = true;

    // Getters and Setters

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isClearExisting() {
        return clearExisting;
    }

    public void setClearExisting(boolean clearExisting) {
        this.clearExisting = clearExisting;
    }

    public List<String> getTenants() {
        return tenants;
    }

    public void setTenants(List<String> tenants) {
        this.tenants = tenants;
    }

    public String getDataSource() {
        return dataSource;
    }

    public void setDataSource(String dataSource) {
        this.dataSource = dataSource;
    }

    public int getBatchSize() {
        return batchSize;
    }

    public void setBatchSize(int batchSize) {
        this.batchSize = batchSize;
    }

    public boolean isSkipIfExists() {
        return skipIfExists;
    }

    public void setSkipIfExists(boolean skipIfExists) {
        this.skipIfExists = skipIfExists;
    }
}
