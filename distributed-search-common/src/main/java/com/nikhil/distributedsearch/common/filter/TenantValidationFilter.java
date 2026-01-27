package com.nikhil.distributedsearch.common.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.nikhil.distributedsearch.common.dto.ErrorResponse;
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
 * Filter to validate tenant headers and set up tenant context.
 * Executes early in the filter chain to ensure proper exception handling.
 * 
 * Order 3: After CorrelationIdFilter (1) and RequestLoggingFilter (2)
 */
@Component
@Order(3)
public class TenantValidationFilter extends OncePerRequestFilter {
    
    private static final Logger log = LoggerFactory.getLogger(TenantValidationFilter.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule());
    
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        // Don't validate actuator endpoints, static resources, and swagger UI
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
    protected void doFilterInternal(HttpServletRequest request, 
                                   HttpServletResponse response, 
                                   FilterChain filterChain) 
            throws ServletException, IOException {
        
        String tenantID = request.getHeader("X-Tenant-ID");
        String path = request.getRequestURI();
        String method = request.getMethod();
        
        log.debug("Validating tenant for request: {} {}", method, path);
        
        // Allow OPTIONS requests for CORS preflight without tenant validation
        if ("OPTIONS".equalsIgnoreCase(method)) {
            log.debug("Allowing OPTIONS request for CORS preflight: {}", path);
            filterChain.doFilter(request, response);
            return;
        }
        
        try {
            // Check 1: Missing TenantID
            if (tenantID == null) {
                log.warn("Request rejected: X-Tenant-ID header missing for path: {}", path);
                sendErrorResponse(response, HttpStatus.BAD_REQUEST, 
                    "TenantID not present in the Request Header",
                    "TENANT_NOT_FOUND", path);
                return;
            }
            
            // Check 2: Invalid TenantID
            if (!tenantID.equals("tenant1") && !tenantID.equals("tenant2")) {
                log.warn("Request rejected: Invalid TenantID '{}' for path: {}", tenantID, path);
                sendErrorResponse(response, HttpStatus.BAD_REQUEST,
                    "Invalid TenantID present in the Request Header",
                    "TENANT_NOT_FOUND", path);
                return;
            }
            
            // Add tenant to MDC for logging
            MDC.put("tenantId", tenantID);
            TenantContext.setCurrentTenant(tenantID);
            
            log.debug("Request accepted for tenant: {}", tenantID);
            
            filterChain.doFilter(request, response);
            
        } finally {
            // Clean up MDC and context
            MDC.remove("tenantId");
            TenantContext.clear();
        }
    }
    
    /**
     * Send a JSON error response directly from the filter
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
