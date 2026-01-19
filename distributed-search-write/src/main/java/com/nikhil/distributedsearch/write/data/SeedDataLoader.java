package com.nikhil.distributedsearch.write.data;

import com.nikhil.distributedsearch.write.data.config.SeedDataConfig;
import com.nikhil.distributedsearch.write.data.service.SeedDataService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(100) // Run after other initialization tasks
@ConditionalOnProperty(
    name = "seed-data.enabled",
    havingValue = "true",
    matchIfMissing = false
)
public class SeedDataLoader implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedDataLoader.class);

    private final SeedDataService seedDataService;
    private final SeedDataConfig seedDataConfig;

    public SeedDataLoader(SeedDataService seedDataService, SeedDataConfig seedDataConfig) {
        this.seedDataService = seedDataService;
        this.seedDataConfig = seedDataConfig;
    }

    @Override
    public void run(String... args) {
        log.info("========================================");
        log.info("Starting Seed Data Initialization");
        log.info("========================================");
        log.info("Configuration:");
        log.info("  Enabled: {}", seedDataConfig.isEnabled());
        log.info("  Clear Existing: {}", seedDataConfig.isClearExisting());
        log.info("  Skip If Exists: {}", seedDataConfig.isSkipIfExists());
        log.info("  Tenants: {}", seedDataConfig.getTenants());
        log.info("  Data Source: {}", seedDataConfig.getDataSource());
        log.info("  Batch Size: {}", seedDataConfig.getBatchSize());
        log.info("========================================");

        try {
            int totalLoaded = seedDataService.loadSeedDataForAllTenants();
            
            log.info("========================================");
            log.info("Seed Data Initialization Completed");
            log.info("Total Documents Loaded: {}", totalLoaded);
            log.info("========================================");
            
        } catch (Exception e) {
            log.error("========================================");
            log.error("Seed Data Initialization Failed");
            log.error("Error: {}", e.getMessage(), e);
            log.error("========================================");
        }
    }
}
