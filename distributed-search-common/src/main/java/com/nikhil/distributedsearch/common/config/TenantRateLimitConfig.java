package com.nikhil.distributedsearch.common.config;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;

import java.time.Duration;

public class TenantRateLimitConfig {

    public static Bucket createBucket() {
        Bandwidth limit = Bandwidth.classic(
                10,
                Refill.intervally(1, Duration.ofMinutes(1))
        );
        return Bucket.builder().addLimit(limit).build();
    }
}