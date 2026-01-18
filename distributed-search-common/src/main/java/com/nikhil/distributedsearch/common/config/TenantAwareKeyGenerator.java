package com.nikhil.distributedsearch.common.config;

import com.nikhil.distributedsearch.common.filter.TenantContext;
import org.springframework.cache.interceptor.KeyGenerator;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * Custom cache key generator that includes tenant ID in the cache key.
 * This ensures proper tenant isolation for cached data.
 * 
 * Cache key format: "tenantId_methodParams"
 * Example: "tenant1_[id123]" or "tenant2_[isbn978-1234567890]"
 */
@Component("tenantAwareKeyGenerator")
public class TenantAwareKeyGenerator implements KeyGenerator {

    @Override
    public Object generate(Object target, Method method, Object... params) {
        String tenantId = TenantContext.getCurrentTenant();
        
        // Handle null tenant (shouldn't happen in normal flow, but defensive)
        if (tenantId == null) {
            tenantId = "unknown";
        }
        
        // Create cache key: tenantId + "_" + method parameters
        String paramsKey = Arrays.toString(params);
        return tenantId + "_" + paramsKey;
    }
}
