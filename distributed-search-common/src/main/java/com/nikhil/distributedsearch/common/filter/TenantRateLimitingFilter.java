package com.nikhil.distributedsearch.common.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.nikhil.distributedsearch.common.dto.ErrorResponse;
import com.nikhil.distributedsearch.common.service.impl.TenantBucketService;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filter to enforce rate limiting per tenant.
 * Executes after tenant validation.
 * 
 * Order 4: After TenantValidationFilter (3)
 */
@Component
@Order(4)
public class TenantRateLimitingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(TenantRateLimitingFilter.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule());
    
    private final TenantBucketService tenantBucketService;

    public TenantRateLimitingFilter(TenantBucketService tenantBucketService) {
        this.tenantBucketService = tenantBucketService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        // Don't rate limit actuator endpoints, static resources, and swagger UI
        return path.startsWith("/actuator") 
            || path.startsWith("/swagger-ui") 
            || path.startsWith("/v3/api-docs")
            || path.startsWith("/index.html")
            || path.equals("/")
            || path.endsWith(".html")
            || path.endsWith(".css")
            || path.endsWith(".js")
            || path.endsWith(".ico");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        // Allow OPTIONS requests for CORS preflight without rate limiting
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            log.debug("Allowing OPTIONS request for CORS preflight: {}", request.getRequestURI());
            filterChain.doFilter(request, response);
            return;
        }

        // Fixed: Use "X-Tenant-ID" to match TenantValidationFilter
        // Note: TenantValidationFilter already validated this header, so it's guaranteed to exist
        String tenantId = request.getHeader("X-Tenant-ID");

        Bucket bucket = tenantBucketService.resolveBucket(tenantId);

        if (bucket.tryConsume(1)) {
            filterChain.doFilter(request, response);
        } else {
            log.warn("Rate limit exceeded for tenant: {}", tenantId);
            sendErrorResponse(response, HttpStatus.TOO_MANY_REQUESTS,
                    "Rate limit exceeded for tenant: " + tenantId,
                    "RATE_LIMIT_EXCEEDED",
                    request.getRequestURI());
        }
    }
    
    /**
     * Send a JSON error response with correlation ID
     */
    private void sendErrorResponse(HttpServletResponse response, HttpStatus status,
                                   String message, String errorCode, String path) throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        
        ErrorResponse errorResponse = new ErrorResponse(
            status.value(),
            status.getReasonPhrase(),
            message,
            errorCode,
            path
        );
        
        // Add correlation ID if available from MDC
        String correlationId = MDC.get("correlationId");
        if (correlationId != null) {
            errorResponse.setCorrelationId(correlationId);
        }
        
        String jsonResponse = OBJECT_MAPPER.writeValueAsString(errorResponse);
        response.getWriter().write(jsonResponse);
        response.getWriter().flush();
    }
}