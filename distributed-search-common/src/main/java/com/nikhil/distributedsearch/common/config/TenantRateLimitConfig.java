package com.nikhil.distributedsearch.common.config;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;

import java.time.Duration;

public class TenantRateLimitConfig {

    public static Bucket createBucket() {
        Bandwidth limit = Bandwidth.simple(1000, Duration.ofSeconds(1));
        return Bucket.builder().addLimit(limit).build();
    }
}