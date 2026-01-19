package com.nikhil.distributedsearch.common.config;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;

import java.time.Duration;

public class TenantRateLimitConfig {

    public static Bucket createBucket() {
        // Allow 100 requests per minute with smooth refilling
        // Using simple() instead of classic() to start with full capacity
        // simple() automatically initializes with full tokens
        Bandwidth limit = Bandwidth.simple(100, Duration.ofMinutes(1));
        return Bucket.builder().addLimit(limit).build();
    }
}