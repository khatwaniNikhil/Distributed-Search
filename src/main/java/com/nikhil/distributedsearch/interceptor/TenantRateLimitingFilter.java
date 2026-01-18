package com.nikhil.distributedsearch.interceptor;

import com.nikhil.distributedsearch.service.impl.TenantBucketService;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class TenantRateLimitingFilter extends OncePerRequestFilter {

    private final TenantBucketService tenantBucketService;

    public TenantRateLimitingFilter(TenantBucketService tenantBucketService) {
        this.tenantBucketService = tenantBucketService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // Skip this filter for actuator endpoints
        String path = request.getRequestURI();
        return path.startsWith("/actuator");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String tenantId = request.getHeader("TenantId");

        if (tenantId == null || tenantId.isBlank()) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            response.getWriter().write("Missing TenantId header");
            return;
        }

        Bucket bucket = tenantBucketService.resolveBucket(tenantId);

        if (bucket.tryConsume(1)) {
            filterChain.doFilter(request, response);
        } else {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.getWriter().write("Rate limit exceeded for tenant " + tenantId);
        }
    }
}