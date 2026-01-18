package com.nikhil.distributedsearch.common.service.impl;

import com.nikhil.distributedsearch.common.config.TenantRateLimitConfig;
import io.github.bucket4j.Bucket;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class TenantBucketService {

    private final Map<String, Bucket> tenantBuckets = new ConcurrentHashMap<>();

    public Bucket resolveBucket(String tenantId) {
        return tenantBuckets.computeIfAbsent(
                tenantId,
                id -> TenantRateLimitConfig.createBucket()
        );
    }
}
