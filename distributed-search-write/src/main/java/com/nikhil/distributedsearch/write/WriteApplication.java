package com.nikhil.distributedsearch.write;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot application for Book Command/Write service.
 * Handles all write operations (POST, DELETE endpoints).
 * Port: 8081
 */
@SpringBootApplication(scanBasePackages = {
    "com.nikhil.distributedsearch.write",
    "com.nikhil.distributedsearch.common"
})
public class WriteApplication {

    public static void main(String[] args) {
        SpringApplication.run(WriteApplication.class, args);
    }
}
