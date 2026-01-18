package com.nikhil.distributedsearch.read;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

/**
 * Spring Boot application for Book Query/Read service.
 * Handles all read operations (GET endpoints).
 * Port: 8080
 */
@SpringBootApplication(scanBasePackages = {
    "com.nikhil.distributedsearch.read",
    "com.nikhil.distributedsearch.common"
})
@EnableCaching
public class ReadApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReadApplication.class, args);
    }
}
