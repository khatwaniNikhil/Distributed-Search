# Exception Handling & Logging Implementation Plan

## Executive Summary

This plan addresses critical production readiness issues related to exception handling and logging in the Distributed Search application. The current codebase has **5 empty catch blocks** that silently swallow exceptions, uses `System.out.println` instead of proper logging, and lacks comprehensive error handling patterns.

---

## Current State Analysis

### Critical Issues Identified

1. **Empty Catch Blocks (5 locations in DefaultBookService.java)**
   - Line 44: `getById()` - IOException silently ignored
   - Line 68: `getByIsbn()` - IOException silently ignored  
   - Line 116: `deleteAll()` - IOException silently ignored
   - Line 129: `deleteById()` - IOException silently ignored
   - Line 150: `searchBooks()` - IOException silently ignored

2. **Poor Logging Practices**
   - `System.out.println` used in SeedDataLoader.java (line 28)
   - No structured logging framework configured
   - No correlation IDs for distributed tracing
   - No log levels or contextual information

3. **Incomplete Exception Handling**
   - GlobalExceptionHandler only handles TenantNotFoundException
   - No handling for: IOException, ElasticsearchException, validation errors, etc.
   - Controllers throw IOExceptions without proper handling
   - No standardized error response format

4. **Missing Observability**
   - No request/response logging
   - No performance metrics logging
   - No audit trail for data modifications
   - No error rate monitoring

---

## Implementation Plan Overview

**Total Estimated Effort:** 12-16 hours  
**Priority:** P0 (Critical - Required for Production)  
**Dependencies:** None  


---

## Phase 1: Setup Logging Framework (2 hours)

### 1.1 Verify Dependencies (Already Available)

Spring Boot Starter already includes SLF4J and Logback:
- `spring-boot-starter-web` includes `spring-boot-starter-logging`
- No additional dependencies needed

### 1.2 Create Logging Configuration

**File:** `src/main/resources/logback-spring.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<configuration>
    <include resource="org/springframework/boot/logging/logback/defaults.xml"/>
    
    <!-- Console Appender with JSON format for production -->
    <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n</pattern>
        </encoder>
    </appender>
    
    <!-- File Appender for persistent logs -->
    <appender name="FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <file>logs/application.log</file>
        <rollingPolicy class="ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy">
            <fileNamePattern>logs/application-%d{yyyy-MM-dd}.%i.log</fileNamePattern>
            <maxFileSize>10MB</maxFileSize>
            <maxHistory>30</maxHistory>
            <totalSizeCap>1GB</totalSizeCap>
        </rollingPolicy>
        <encoder>
            <pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} [%X{correlationId}] [%X{tenantId}] - %msg%n</pattern>
        </encoder>
    </appender>
    
    <root level="INFO">
        <appender-ref ref="CONSOLE"/>
        <appender-ref ref="FILE"/>
    </root>
    
    <!-- Application specific logging -->
    <logger name="com.nikhil.distributedsearch" level="DEBUG"/>
    
    <!-- Elasticsearch client logging -->
    <logger name="org.elasticsearch.client" level="WARN"/>
    <logger name="co.elastic.clients" level="WARN"/>
</configuration>
```

### 1.3 Update application.properties

Add logging configuration:
```properties
# Logging Configuration
logging.level.root=INFO
logging.level.com.nikhil.distributedsearch=DEBUG
logging.pattern.console=%d{yyyy-MM-dd HH:mm:ss} - %msg%n
logging.file.name=logs/application.log
logging.logback.rollingpolicy.max-file-size=10MB
logging.logback.rollingpolicy.max-history=30
```


---

## Phase 2: Create Custom Exception Classes (1.5 hours)

### 2.1 Create Base Exception Class

**File:** `src/main/java/com/nikhil/distributedsearch/exception/BookServiceException.java`

```java
package com.nikhil.distributedsearch.exception;

public class BookServiceException extends RuntimeException {
    private final String errorCode;
    
    public BookServiceException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
    }
    
    public BookServiceException(String message, String errorCode, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
    
    public String getErrorCode() {
        return errorCode;
    }
}
```

### 2.2 Create Specific Exception Classes

**ElasticsearchOperationException.java:**
```java
package com.nikhil.distributedsearch.exception;

public class ElasticsearchOperationException extends BookServiceException {
    public ElasticsearchOperationException(String message, Throwable cause) {
        super(message, "ES_OPERATION_FAILED", cause);
    }
}
```

**BookRetrievalException.java:**
```java
package com.nikhil.distributedsearch.exception;

public class BookRetrievalException extends BookServiceException {
    public BookRetrievalException(String message, Throwable cause) {
        super(message, "BOOK_RETRIEVAL_FAILED", cause);
    }
}
```

**BookDeletionException.java:**
```java
package com.nikhil.distributedsearch.exception;

public class BookDeletionException extends BookServiceException {
    public BookDeletionException(String message, Throwable cause) {
        super(message, "BOOK_DELETION_FAILED", cause);
    }
}
```

**SearchOperationException.java:**
```java
package com.nikhil.distributedsearch.exception;

public class SearchOperationException extends BookServiceException {
    public SearchOperationException(String message, Throwable cause) {
        super(message, "SEARCH_OPERATION_FAILED", cause);
    }
}
```


---

## Phase 3: Fix Empty Catch Blocks in DefaultBookService (3 hours)

### 3.1 Add Logger to DefaultBookService

```java
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class DefaultBookService implements BookService {
    
    private static final Logger log = LoggerFactory.getLogger(DefaultBookService.class);
    private final ElasticsearchClientProvider elasticsearchClientProvider;
    
    // ... constructor
}
```

### 3.2 Fix getById() Method

**Before (Line 33-50):**
```java
@Cacheable(value = "booksCache")
@Override
public Optional<Book> getById(String id) {
    ElasticsearchClient client = elasticsearchClientProvider.getClient(TenantContext.getCurrentTenant());
    GetResponse<Book> response = null;
    try {
        response = client.get(g -> g.index("books").id(id), Book.class);
    } catch (IOException e) {}
    if(response.source()!=null) {
        return Optional.of(response.source());
    } else {
        return Optional.empty();
    }
}
```

**After:**
```java
@Cacheable(value = "booksCache")
@Override
public Optional<Book> getById(String id) {
    String tenantId = TenantContext.getCurrentTenant();
    log.debug("Retrieving book by id: {} for tenant: {}", id, tenantId);
    
    try {
        ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
        GetResponse<Book> response = client.get(g -> g.index("books").id(id), Book.class);
        
        if (response.found() && response.source() != null) {
            log.debug("Successfully retrieved book with id: {} for tenant: {}", id, tenantId);
            return Optional.of(response.source());
        } else {
            log.debug("Book not found with id: {} for tenant: {}", id, tenantId);
            return Optional.empty();
        }
    } catch (IOException e) {
        log.error("Failed to retrieve book with id: {} for tenant: {}. Error: {}", 
                  id, tenantId, e.getMessage(), e);
        throw new BookRetrievalException(
            String.format("Failed to retrieve book with id: %s", id), e);
    }
}
```

### 3.3 Fix getByIsbn() Method

**After:**
```java
@Override
public Optional<Book> getByIsbn(String isbn) {
    String tenantId = TenantContext.getCurrentTenant();
    log.debug("Searching book by ISBN: {} for tenant: {}", isbn, tenantId);
    
    try {
        ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
        
        Query matchQuery = MatchQuery.of(m -> m
                .field("isbn")
                .query(isbn)
        )._toQuery();
        
        SearchRequest searchRequest = SearchRequest.of(s -> s
                .index("books")
                .query(matchQuery)
        );
        
        SearchResponse<Book> response = client.search(searchRequest, Book.class);
        List<Hit<Book>> hits = response.hits().hits();
        
        if (!hits.isEmpty()) {
            Book book = hits.get(0).source();
            log.debug("Found book with ISBN: {} for tenant: {}", isbn, tenantId);
            return Optional.ofNullable(book);
        }
        
        log.debug("No book found with ISBN: {} for tenant: {}", isbn, tenantId);
        return Optional.empty();
        
    } catch (IOException e) {
        log.error("Failed to search book by ISBN: {} for tenant: {}. Error: {}", 
                  isbn, tenantId, e.getMessage(), e);
        throw new SearchOperationException(
            String.format("Failed to search book by ISBN: %s", isbn), e);
    }
}
```

### 3.4 Fix deleteAll() Method

**After:**
```java
@Override
public void deleteAll() {
    String tenantId = TenantContext.getCurrentTenant();
    log.info("Deleting all books for tenant: {}", tenantId);
    
    try {
        ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
        
        Query matchAllQuery = new Query.Builder()
                .matchAll(m -> m)
                .build();
        
        DeleteByQueryRequest request = DeleteByQueryRequest.of(d -> d
                .index("books")
                .query(matchAllQuery)
        );
        
        DeleteByQueryResponse response = client.deleteByQuery(request);
        log.info("Successfully deleted {} books for tenant: {}", 
                 response.deleted(), tenantId);
                 
    } catch (IOException e) {
        log.error("Failed to delete all books for tenant: {}. Error: {}", 
                  tenantId, e.getMessage(), e);
        throw new BookDeletionException(
            "Failed to delete all books", e);
    }
}
```

### 3.5 Fix deleteById() Method

**After:**
```java
@Override
public void deleteById(String id) {
    String tenantId = TenantContext.getCurrentTenant();
    log.info("Deleting book with id: {} for tenant: {}", id, tenantId);
    
    try {
        ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
        
        DeleteRequest request = DeleteRequest.of(d -> d
                .index("books")
                .id(id)
        );
        
        DeleteResponse response = client.delete(request);
        
        if (response.result().jsonValue().equals("deleted")) {
            log.info("Successfully deleted book with id: {} for tenant: {}", id, tenantId);
        } else {
            log.warn("Delete operation returned result: {} for book id: {} and tenant: {}", 
                     response.result(), id, tenantId);
        }
        
    } catch (IOException e) {
        log.error("Failed to delete book with id: {} for tenant: {}. Error: {}", 
                  id, tenantId, e.getMessage(), e);
        throw new BookDeletionException(
            String.format("Failed to delete book with id: %s", id), e);
    }
}
```

### 3.6 Fix searchBooks() Method

**After:**
```java
@Override
public List<Book> searchBooks(String text) {
    String tenantId = TenantContext.getCurrentTenant();
    log.debug("Searching books with query: '{}' for tenant: {}", text, tenantId);
    
    try {
        ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
        
        Query simpleQueryStringQuery = SimpleQueryStringQuery.of(sq -> sq.query(text))._toQuery();
        
        SearchRequest searchRequest = SearchRequest.of(sr -> sr
                .index("books")
                .query(simpleQueryStringQuery)
        );
        
        SearchResponse<Book> response = client.search(searchRequest, Book.class);
        List<Hit<Book>> hits = response.hits().hits();
        
        List<Book> books = hits.stream()
                .map(Hit::source)
                .toList();
        
        log.debug("Found {} books for query: '{}' in tenant: {}", books.size(), text, tenantId);
        return books;
        
    } catch (IOException e) {
        log.error("Failed to search books with query: '{}' for tenant: {}. Error: {}", 
                  text, tenantId, e.getMessage(), e);
        throw new SearchOperationException(
            String.format("Failed to search books with query: %s", text), e);
    }
}
```

### 3.7 Update create() Method with Better Logging

```java
@Override
public String create(Book book) throws DuplicateIsbnException {
    String tenantId = TenantContext.getCurrentTenant();
    log.info("Creating book with ISBN: {} for tenant: {}", book.getIsbn(), tenantId);
    
    if (getByIsbn(book.getIsbn()).isEmpty()) {
        try {
            ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
            IndexResponse response = client.index(i -> i
                    .index("books")
                    .id(book.getId())
                    .document(book)
            );
            
            log.info("Successfully created book with id: {} for tenant: {}", response.id(), tenantId);
            return response.id();
            
        } catch (IOException e) {
            log.error("Failed to create book with ISBN: {} for tenant: {}. Error: {}", 
                      book.getIsbn(), tenantId, e.getMessage(), e);
            throw new ElasticsearchOperationException(
                String.format("Failed to create book with ISBN: %s", book.getIsbn()), e);
        }
    } else {
        log.warn("Attempted to create duplicate book with ISBN: {} for tenant: {}", 
                 book.getIsbn(), tenantId);
        throw new DuplicateIsbnException(
            String.format("The provided ISBN: %s already exists.", book.getIsbn()));
    }
}
```


---

## Phase 4: Enhance GlobalExceptionHandler (2 hours)

### 4.1 Create Standardized Error Response DTO

**File:** `src/main/java/com/nikhil/distributedsearch/dto/ErrorResponse.java`

```java
package com.nikhil.distributedsearch.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {
    private LocalDateTime timestamp;
    private int status;
    private String error;
    private String message;
    private String errorCode;
    private String path;
    private String correlationId;
    
    public ErrorResponse(int status, String error, String message, String errorCode, String path) {
        this.timestamp = LocalDateTime.now();
        this.status = status;
        this.error = error;
        this.message = message;
        this.errorCode = errorCode;
        this.path = path;
    }
    
    // Getters and setters
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
    
    public int getStatus() { return status; }
    public void setStatus(int status) { this.status = status; }
    
    public String getError() { return error; }
    public void setError(String error) { this.error = error; }
    
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    
    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
    
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    
    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }
}
```

### 4.2 Enhanced GlobalExceptionHandler

**File:** `src/main/java/com/nikhil/distributedsearch/exception/GlobalExceptionHandler.java`

```java
package com.nikhil.distributedsearch.exception;

import com.nikhil.distributedsearch.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

@ControllerAdvice
public class GlobalExceptionHandler {
    
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    
    @ExceptionHandler(BookNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleBookNotFoundException(
            BookNotFoundException ex, HttpServletRequest request) {
        log.warn("Book not found: {}", ex.getMessage());
        
        ErrorResponse error = createErrorResponse(
            HttpStatus.NOT_FOUND,
            ex.getMessage(),
            "BOOK_NOT_FOUND",
            request.getRequestURI()
        );
        
        return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
    }
    
    @ExceptionHandler(DuplicateIsbnException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateIsbnException(
            DuplicateIsbnException ex, HttpServletRequest request) {
        log.warn("Duplicate ISBN attempted: {}", ex.getMessage());
        
        ErrorResponse error = createErrorResponse(
            HttpStatus.CONFLICT,
            ex.getMessage(),
            "DUPLICATE_ISBN",
            request.getRequestURI()
        );
        
        return new ResponseEntity<>(error, HttpStatus.CONFLICT);
    }
    
    @ExceptionHandler(TenantNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleTenantNotFoundException(
            TenantNotFoundException ex, HttpServletRequest request) {
        log.error("Tenant not found: {}", ex.getMessage());
        
        ErrorResponse error = createErrorResponse(
            HttpStatus.BAD_REQUEST,
            ex.getMessage(),
            "TENANT_NOT_FOUND",
            request.getRequestURI()
        );
        
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }
    
    @ExceptionHandler(BookRetrievalException.class)
    public ResponseEntity<ErrorResponse> handleBookRetrievalException(
            BookRetrievalException ex, HttpServletRequest request) {
        log.error("Book retrieval failed: {}", ex.getMessage(), ex);
        
        ErrorResponse error = createErrorResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Failed to retrieve book from database",
            ex.getErrorCode(),
            request.getRequestURI()
        );
        
        return new ResponseEntity<>(error, HttpStatus.INTERNAL_SERVER_ERROR);
    }
    
    @ExceptionHandler(SearchOperationException.class)
    public ResponseEntity<ErrorResponse> handleSearchOperationException(
            SearchOperationException ex, HttpServletRequest request) {
        log.error("Search operation failed: {}", ex.getMessage(), ex);
        
        ErrorResponse error = createErrorResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Search operation failed",
            ex.getErrorCode(),
            request.getRequestURI()
        );
        
        return new ResponseEntity<>(error, HttpStatus.INTERNAL_SERVER_ERROR);
    }
    
    @ExceptionHandler(BookDeletionException.class)
    public ResponseEntity<ErrorResponse> handleBookDeletionException(
            BookDeletionException ex, HttpServletRequest request) {
        log.error("Book deletion failed: {}", ex.getMessage(), ex);
        
        ErrorResponse error = createErrorResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Failed to delete book",
            ex.getErrorCode(),
            request.getRequestURI()
        );
        
        return new ResponseEntity<>(error, HttpStatus.INTERNAL_SERVER_ERROR);
    }
    
    @ExceptionHandler(ElasticsearchOperationException.class)
    public ResponseEntity<ErrorResponse> handleElasticsearchOperationException(
            ElasticsearchOperationException ex, HttpServletRequest request) {
        log.error("Elasticsearch operation failed: {}", ex.getMessage(), ex);
        
        ErrorResponse error = createErrorResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Database operation failed",
            ex.getErrorCode(),
            request.getRequestURI()
        );
        
        return new ResponseEntity<>(error, HttpStatus.INTERNAL_SERVER_ERROR);
    }
    
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        String errorMessage = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));
        
        log.warn("Validation failed: {}", errorMessage);
        
        ErrorResponse error = createErrorResponse(
            HttpStatus.BAD_REQUEST,
            "Validation failed: " + errorMessage,
            "VALIDATION_ERROR",
            request.getRequestURI()
        );
        
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }
    
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatchException(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        log.warn("Type mismatch: {}", ex.getMessage());
        
        ErrorResponse error = createErrorResponse(
            HttpStatus.BAD_REQUEST,
            String.format("Invalid value for parameter '%s'", ex.getName()),
            "TYPE_MISMATCH",
            request.getRequestURI()
        );
        
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }
    
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(
            Exception ex, HttpServletRequest request) {
        log.error("Unexpected error occurred: {}", ex.getMessage(), ex);
        
        ErrorResponse error = createErrorResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "An unexpected error occurred",
            "INTERNAL_SERVER_ERROR",
            request.getRequestURI()
        );
        
        return new ResponseEntity<>(error, HttpStatus.INTERNAL_SERVER_ERROR);
    }
    
    private ErrorResponse createErrorResponse(HttpStatus status, String message, 
                                             String errorCode, String path) {
        ErrorResponse error = new ErrorResponse(
            status.value(),
            status.getReasonPhrase(),
            message,
            errorCode,
            path
        );
        
        // Add correlation ID if available
        String correlationId = MDC.get("correlationId");
        if (correlationId != null) {
            error.setCorrelationId(correlationId);
        }
        
        return error;
    }
}
```


---

## Phase 5: Add Correlation IDs and Structured Logging (2.5 hours)

### 5.1 Create Correlation ID Filter

**File:** `src/main/java/com/nikhil/distributedsearch/interceptor/CorrelationIdFilter.java`

```java
package com.nikhil.distributedsearch.interceptor;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
@Order(1) // Execute before other filters
public class CorrelationIdFilter extends OncePerRequestFilter {
    
    private static final String CORRELATION_ID_HEADER = "X-Correlation-ID";
    private static final String CORRELATION_ID_MDC_KEY = "correlationId";
    
    @Override
    protected void doFilterInternal(HttpServletRequest request, 
                                   HttpServletResponse response, 
                                   FilterChain filterChain) throws ServletException, IOException {
        try {
            // Get or generate correlation ID
            String correlationId = request.getHeader(CORRELATION_ID_HEADER);
            if (correlationId == null || correlationId.isBlank()) {
                correlationId = UUID.randomUUID().toString();
            }
            
            // Add to MDC for logging
            MDC.put(CORRELATION_ID_MDC_KEY, correlationId);
            
            // Add to response header
            response.setHeader(CORRELATION_ID_HEADER, correlationId);
            
            filterChain.doFilter(request, response);
        } finally {
            // Clean up MDC
            MDC.remove(CORRELATION_ID_MDC_KEY);
        }
    }
}
```

### 5.2 Update RequestInterceptor to Add Tenant to MDC

**File:** `src/main/java/com/nikhil/distributedsearch/interceptor/RequestInterceptor.java`

```java
package com.nikhil.distributedsearch.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

@Component
public class RequestInterceptor implements HandlerInterceptor {
    
    private static final Logger log = LoggerFactory.getLogger(RequestInterceptor.class);
    
    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response, Object object) throws Exception {
        String tenantID = request.getHeader("TenantID");
        String path = request.getRequestURI();
        boolean isActuatorEndpoint = path.startsWith("/actuator");
        
        log.debug("Processing request: {} {}", request.getMethod(), path);
        
        if (!isActuatorEndpoint && tenantID == null) {
            log.warn("Request rejected: TenantID header missing for path: {}", path);
            response.getWriter().write("TenantID not present in the Request Header");
            response.setStatus(400);
            return false;
        }
        
        if(!isActuatorEndpoint && !tenantID.equals("tenant1") && !tenantID.equals("tenant2")) {
            log.warn("Request rejected: Invalid TenantID '{}' for path: {}", tenantID, path);
            response.getWriter().write("Invalid TenantID present in the Request Header");
            response.setStatus(400);
            return false;
        }
        
        // Add tenant to MDC for logging
        if (tenantID != null) {
            MDC.put("tenantId", tenantID);
            TenantContext.setCurrentTenant(tenantID);
        }
        
        log.debug("Request accepted for tenant: {}", tenantID);
        return true;
    }
    
    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, 
                          Object handler, ModelAndView modelAndView) {
        MDC.remove("tenantId");
        TenantContext.clear();
    }
}
```

### 5.3 Add Request/Response Logging Filter

**File:** `src/main/java/com/nikhil/distributedsearch/interceptor/RequestLoggingFilter.java`

```java
package com.nikhil.distributedsearch.interceptor;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.util.Enumeration;

@Component
@Order(2) // Execute after CorrelationIdFilter
public class RequestLoggingFilter extends OncePerRequestFilter {
    
    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);
    
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/actuator"); // Don't log actuator endpoints
    }
    
    @Override
    protected void doFilterInternal(HttpServletRequest request, 
                                   HttpServletResponse response, 
                                   FilterChain filterChain) throws ServletException, IOException {
        long startTime = System.currentTimeMillis();
        
        // Log request
        logRequest(request);
        
        try {
            filterChain.doFilter(request, response);
        } finally {
            // Log response
            long duration = System.currentTimeMillis() - startTime;
            logResponse(request, response, duration);
        }
    }
    
    private void logRequest(HttpServletRequest request) {
        log.info("Incoming Request: {} {} from {}",
                request.getMethod(),
                request.getRequestURI(),
                request.getRemoteAddr());
        
        if (log.isDebugEnabled()) {
            StringBuilder headers = new StringBuilder();
            Enumeration<String> headerNames = request.getHeaderNames();
            while (headerNames.hasMoreElements()) {
                String headerName = headerNames.nextElement();
                headers.append(headerName).append("=")
                       .append(request.getHeader(headerName)).append("; ");
            }
            log.debug("Request Headers: {}", headers);
        }
    }
    
    private void logResponse(HttpServletRequest request, HttpServletResponse response, long duration) {
        log.info("Outgoing Response: {} {} - Status: {} - Duration: {}ms",
                request.getMethod(),
                request.getRequestURI(),
                response.getStatus(),
                duration);
    }
}
```


---

## Phase 6: Update Controllers with Proper Error Handling (1.5 hours)

### 6.1 Update BookController

**File:** `src/main/java/com/nikhil/distributedsearch/controller/BookController.java`

Add logger and improve error handling:

```java
package com.nikhil.distributedsearch.controller;

import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.nikhil.distributedsearch.model.Book;
import com.nikhil.distributedsearch.service.BookService;
import com.nikhil.distributedsearch.exception.BookNotFoundException;
import com.nikhil.distributedsearch.exception.DuplicateIsbnException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/v1/books")
public class BookController {

    private static final Logger log = LoggerFactory.getLogger(BookController.class);
    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    @ResponseStatus(HttpStatus.OK)
    @GetMapping(value = "/{id}")
    public Book getBookById(@PathVariable String id) throws BookNotFoundException {
        log.debug("GET request for book with id: {}", id);
        return bookService.getById(id)
                .orElseThrow(() -> {
                    log.warn("Book not found with id: {}", id);
                    return new BookNotFoundException("No document found with id: " + id);
                });
    }

    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping(value = "/{id}")
    public void deleteBook(@PathVariable String id) {
        log.info("DELETE request for book with id: {}", id);
        bookService.deleteById(id);
    }

    @ResponseStatus(HttpStatus.ACCEPTED)
    @PostMapping
    public String createBook(@Valid @RequestBody BookDto book) throws DuplicateIsbnException {
        log.info("POST request to create book with ISBN: {}", book.getIsbn());
        String bookId = bookService.create(BookDto.transform(book));
        log.info("Book created successfully with id: {}", bookId);
        return bookId;
    }

    @GetMapping("/search")
    public List<Book> searchBooks(@RequestParam String q) {
        log.debug("Search request with query: {}", q);
        List<Book> results = bookService.searchBooks(q);
        log.debug("Search returned {} results", results.size());
        return results;
    }

    @GetMapping("/fuzzysearch")
    public List<Book> fuzzySearch(@RequestParam String approxTitle) throws IOException {
        log.debug("Fuzzy search request with approxTitle: {}", approxTitle);
        SearchResponse<Book> searchResponse = bookService.fuzzySearch(approxTitle);
        List<Hit<Book>> hitList = searchResponse.hits().hits();

        List<Book> bookList = new ArrayList<>();
        for(Hit<Book> hit : hitList){
            bookList.add(hit.source());
        }
        
        log.debug("Fuzzy search returned {} results", bookList.size());
        return bookList;
    }

    public static class BookDto {
        @NotBlank(message = "Title is required")
        private String title;

        @NotBlank(message = "Author name is required")
        private String authorName;

        @NotBlank(message = "ISBN is required")
        private String isbn;

        static Book transform(BookDto bookDto) {
            Book book = new Book();
            book.setTitle(bookDto.title);
            book.setAuthorName(bookDto.authorName);
            book.setIsbn(bookDto.isbn);
            return book;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getAuthorName() {
            return authorName;
        }

        public void setAuthorName(String authorName) {
            this.authorName = authorName;
        }

        public String getIsbn() {
            return isbn;
        }

        public void setIsbn(String isbn) {
            this.isbn = isbn;
        }
    }
}
```

### 6.2 Update SeedDataLoader

**File:** `src/main/java/com/nikhil/distributedsearch/data/SeedDataLoader.java`

Replace `System.out.println` with proper logging:

```java
package com.nikhil.distributedsearch.data;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.DeleteByQueryRequest;
import com.nikhil.distributedsearch.model.Book;
import com.nikhil.distributedsearch.service.ElasticsearchClientProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Arrays;

@Component
public class SeedDataLoader implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedDataLoader.class);
    private final ElasticsearchClientProvider elasticsearchClientProvider;

    public SeedDataLoader(ElasticsearchClientProvider elasticsearchClientProvider) {
        this.elasticsearchClientProvider = elasticsearchClientProvider;
    }

    @Override
    public void run(String... args) {
        log.info("Starting seed data initialization...");
        
        for(String tenantId: Arrays.asList("tenant1", "tenant2")) {
            try {
                //clear(tenantId);
                init(tenantId);
                log.info("Successfully initialized sample data for tenant: {}", tenantId);
            } catch (Exception e) {
                log.error("Failed to initialize sample data for tenant: {}. Error: {}", 
                         tenantId, e.getMessage(), e);
            }
        }
        
        log.info("Seed data initialization completed");
    }

    private void clear(String tenantId) {
        log.debug("Clearing existing data for tenant: {}", tenantId);
        
        Query matchAllQuery = new Query.Builder()
                .matchAll(m -> m)
                .build();

        DeleteByQueryRequest request = DeleteByQueryRequest.of(d -> d
                .index("books")
                .query(matchAllQuery)
        );
        
        ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);
        try {
            client.deleteByQuery(request);
            log.debug("Cleared existing data for tenant: {}", tenantId);
        } catch (IOException e) {
            log.error("Failed to clear data for tenant: {}. Error: {}", 
                     tenantId, e.getMessage(), e);
            throw new RuntimeException("Failed to clear data for tenant: " + tenantId, e);
        }
    }

    private void init(String tenantId) {
        log.debug("Creating sample books for tenant: {}", tenantId);
        
        try {
            Book book1 = new Book();
            book1.setId("1");
            book1.setTitle("12 rules for life");
            book1.setAuthorName("Jordan Peterson");
            book1.setIsbn("978-0345816023");

            Book book2 = new Book();
            book2.setId("2");
            book2.setTitle("Secret");
            book2.setAuthorName("Rhonda Byrne");
            book2.setIsbn("978-1582701707");

            ElasticsearchClient client = elasticsearchClientProvider.getClient(tenantId);

            if(tenantId.equals("tenant1")) {
                client.index(i -> i
                        .index("books")
                        .id(book1.getId())
                        .document(book1)
                );
                log.debug("Created book '{}' for tenant: {}", book1.getTitle(), tenantId);
            } else {
                client.index(i -> i
                        .index("books")
                        .id(book2.getId())
                        .document(book2)
                );
                log.debug("Created book '{}' for tenant: {}", book2.getTitle(), tenantId);
            }
        } catch (IOException e) {
            log.error("Failed to create sample books for tenant: {}. Error: {}", 
                     tenantId, e.getMessage(), e);
            throw new RuntimeException("Failed to initialize sample data for tenant: " + tenantId, e);
        }
    }
}
```


---

## Phase 7: Environment-Specific Logging Configuration (1 hour)

### 7.1 Create Profile-Specific Configuration Files

**File:** `src/main/resources/application-dev.properties`

```properties
# Development Environment Configuration
logging.level.root=DEBUG
logging.level.com.nikhil.distributedsearch=DEBUG
logging.level.org.springframework.web=DEBUG
logging.level.co.elastic.clients=DEBUG

# Console logging only for development
logging.file.name=

# Pretty print logs in development
spring.output.ansi.enabled=ALWAYS
```

**File:** `src/main/resources/application-prod.properties`

```properties
# Production Environment Configuration
logging.level.root=WARN
logging.level.com.nikhil.distributedsearch=INFO
logging.level.org.springframework.web=WARN
logging.level.co.elastic.clients=ERROR

# File logging for production
logging.file.name=logs/application.log
logging.file.max-size=10MB
logging.file.max-history=30
logging.file.total-size-cap=1GB

# JSON format for log aggregation
logging.pattern.console=%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} [%X{correlationId}] [%X{tenantId}] - %msg%n
```

**File:** `src/main/resources/logback-spring.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<configuration>
    <springProperty scope="context" name="springAppName" source="spring.application.name"/>
    
    <!-- Console Appender -->
    <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder class="ch.qos.logback.classic.encoder.PatternLayoutEncoder">
            <pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %highlight(%-5level) %cyan(%logger{36}) [%X{correlationId}] [%X{tenantId}] - %msg%n</pattern>
        </encoder>
    </appender>
    
    <!-- File Appender for All Logs -->
    <appender name="FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <file>logs/application.log</file>
        <rollingPolicy class="ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy">
            <fileNamePattern>logs/application-%d{yyyy-MM-dd}.%i.log</fileNamePattern>
            <maxFileSize>10MB</maxFileSize>
            <maxHistory>30</maxHistory>
            <totalSizeCap>1GB</totalSizeCap>
        </rollingPolicy>
        <encoder>
            <pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} [%X{correlationId}] [%X{tenantId}] - %msg%n</pattern>
        </encoder>
    </appender>
    
    <!-- Error Log File - Only Errors -->
    <appender name="ERROR_FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <file>logs/error.log</file>
        <filter class="ch.qos.logback.classic.filter.ThresholdFilter">
            <level>ERROR</level>
        </filter>
        <rollingPolicy class="ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy">
            <fileNamePattern>logs/error-%d{yyyy-MM-dd}.%i.log</fileNamePattern>
            <maxFileSize>10MB</maxFileSize>
            <maxHistory>90</maxHistory>
            <totalSizeCap>3GB</totalSizeCap>
        </rollingPolicy>
        <encoder>
            <pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} [%X{correlationId}] [%X{tenantId}] - %msg%n%ex{full}</pattern>
        </encoder>
    </appender>
    
    <!-- Async Appender for Performance -->
    <appender name="ASYNC_FILE" class="ch.qos.logback.classic.AsyncAppender">
        <queueSize>512</queueSize>
        <discardingThreshold>0</discardingThreshold>
        <appender-ref ref="FILE"/>
    </appender>
    
    <!-- Development Profile -->
    <springProfile name="dev">
        <root level="DEBUG">
            <appender-ref ref="CONSOLE"/>
        </root>
        <logger name="com.nikhil.distributedsearch" level="DEBUG"/>
        <logger name="org.springframework.web" level="DEBUG"/>
    </springProfile>
    
    <!-- Production Profile -->
    <springProfile name="prod">
        <root level="WARN">
            <appender-ref ref="CONSOLE"/>
            <appender-ref ref="ASYNC_FILE"/>
            <appender-ref ref="ERROR_FILE"/>
        </root>
        <logger name="com.nikhil.distributedsearch" level="INFO"/>
        <logger name="org.springframework.web" level="WARN"/>
        <logger name="co.elastic.clients" level="ERROR"/>
    </springProfile>
    
    <!-- Default Profile -->
    <springProfile name="!dev &amp; !prod">
        <root level="INFO">
            <appender-ref ref="CONSOLE"/>
            <appender-ref ref="FILE"/>
        </root>
        <logger name="com.nikhil.distributedsearch" level="INFO"/>
    </springProfile>
</configuration>
```

### 7.2 Update .gitignore

```
# Add to .gitignore
logs/
*.log
```


---

## Phase 8: Testing Strategy (2.5 hours)

### 8.1 Create Exception Testing Base Class

**File:** `src/test/java/com/nikhil/distributedsearch/exception/ExceptionHandlingTestBase.java`

```java
package com.nikhil.distributedsearch.exception;

import com.nikhil.distributedsearch.dto.ErrorResponse;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;

public abstract class ExceptionHandlingTestBase {
    
    protected void assertErrorResponse(ResponseEntity<ErrorResponse> response,
                                      int expectedStatus,
                                      String expectedErrorCode,
                                      String expectedMessageContains) {
        assertNotNull(response);
        assertEquals(expectedStatus, response.getStatusCodeValue());
        
        ErrorResponse error = response.getBody();
        assertNotNull(error);
        assertEquals(expectedStatus, error.getStatus());
        assertEquals(expectedErrorCode, error.getErrorCode());
        assertTrue(error.getMessage().contains(expectedMessageContains),
                  "Expected message to contain: " + expectedMessageContains + " but was: " + error.getMessage());
        assertNotNull(error.getTimestamp());
    }
}
```

### 8.2 Unit Tests for GlobalExceptionHandler

**File:** `src/test/java/com/nikhil/distributedsearch/exception/GlobalExceptionHandlerTest.java`

```java
package com.nikhil.distributedsearch.exception;

import com.nikhil.distributedsearch.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {
    
    private GlobalExceptionHandler handler;
    
    @Mock
    private HttpServletRequest request;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        handler = new GlobalExceptionHandler();
        when(request.getRequestURI()).thenReturn("/v1/books/123");
    }
    
    @Test
    void testHandleBookNotFoundException() {
        BookNotFoundException ex = new BookNotFoundException("Book not found");
        
        ResponseEntity<ErrorResponse> response = handler.handleBookNotFoundException(ex, request);
        
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        ErrorResponse error = response.getBody();
        assertNotNull(error);
        assertEquals("BOOK_NOT_FOUND", error.getErrorCode());
        assertEquals("Book not found", error.getMessage());
    }
    
    @Test
    void testHandleDuplicateIsbnException() {
        DuplicateIsbnException ex = new DuplicateIsbnException("ISBN already exists");
        
        ResponseEntity<ErrorResponse> response = handler.handleDuplicateIsbnException(ex, request);
        
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        ErrorResponse error = response.getBody();
        assertNotNull(error);
        assertEquals("DUPLICATE_ISBN", error.getErrorCode());
    }
    
    @Test
    void testHandleBookRetrievalException() {
        IOException cause = new IOException("Connection timeout");
        BookRetrievalException ex = new BookRetrievalException("Failed to retrieve", cause);
        
        ResponseEntity<ErrorResponse> response = handler.handleBookRetrievalException(ex, request);
        
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        ErrorResponse error = response.getBody();
        assertNotNull(error);
        assertEquals("BOOK_RETRIEVAL_FAILED", error.getErrorCode());
    }
    
    @Test
    void testHandleGenericException() {
        Exception ex = new RuntimeException("Unexpected error");
        
        ResponseEntity<ErrorResponse> response = handler.handleGenericException(ex, request);
        
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        ErrorResponse error = response.getBody();
        assertNotNull(error);
        assertEquals("INTERNAL_SERVER_ERROR", error.getErrorCode());
        assertEquals("An unexpected error occurred", error.getMessage());
    }
}
```

### 8.3 Integration Tests for Exception Scenarios

**File:** `src/test/java/com/nikhil/distributedsearch/controller/BookControllerExceptionIT.java`

```java
package com.nikhil.distributedsearch.controller;

import com.nikhil.distributedsearch.BookElasticsearchContainer;
import com.nikhil.distributedsearch.exception.BookNotFoundException;
import com.nikhil.distributedsearch.service.BookService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class BookControllerExceptionIT extends BookElasticsearchContainer {
    
    @Autowired
    private MockMvc mockMvc;
    
    @MockBean
    private BookService bookService;
    
    @Test
    void testGetBookById_NotFound() throws Exception {
        when(bookService.getById(anyString())).thenReturn(Optional.empty());
        
        mockMvc.perform(get("/v1/books/nonexistent")
                .header("TenantID", "tenant1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("BOOK_NOT_FOUND"))
                .andExpect(jsonPath("$.status").value(404));
    }
    
    @Test
    void testCreateBook_ValidationError() throws Exception {
        String invalidJson = "{ \"title\": \"\", \"authorName\": \"\", \"isbn\": \"\" }";
        
        mockMvc.perform(post("/v1/books")
                .header("TenantID", "tenant1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }
    
    @Test
    void testRequestWithoutTenantHeader() throws Exception {
        mockMvc.perform(get("/v1/books/123"))
                .andExpect(status().isBadRequest());
    }
}
```

### 8.4 Logging Test Verification

**File:** `src/test/java/com/nikhil/distributedsearch/service/DefaultBookServiceLoggingTest.java`

```java
package com.nikhil.distributedsearch.service;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.nikhil.distributedsearch.exception.BookRetrievalException;
import com.nikhil.distributedsearch.interceptor.TenantContext;
import com.nikhil.distributedsearch.service.impl.DefaultBookService;
import co.elastic.clients.elasticsearch.ElasticsearchClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DefaultBookServiceLoggingTest {
    
    @Mock
    private ElasticsearchClientProvider clientProvider;
    
    @Mock
    private ElasticsearchClient client;
    
    private DefaultBookService bookService;
    private ListAppender<ILoggingEvent> listAppender;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        bookService = new DefaultBookService(clientProvider);
        
        // Setup log capture
        Logger logger = (Logger) LoggerFactory.getLogger(DefaultBookService.class);
        listAppender = new ListAppender<>();
        listAppender.start();
        logger.addAppender(listAppender);
        
        TenantContext.setCurrentTenant("tenant1");
        when(clientProvider.getClient("tenant1")).thenReturn(client);
    }
    
    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }
    
    @Test
    void testGetById_LogsError_WhenIOExceptionOccurs() throws IOException {
        when(client.get(any(), any())).thenThrow(new IOException("Connection failed"));
        
        assertThrows(BookRetrievalException.class, () -> bookService.getById("123"));
        
        List<ILoggingEvent> logsList = listAppender.list;
        assertTrue(logsList.stream()
                .anyMatch(event -> event.getLevel() == Level.ERROR && 
                                   event.getMessage().contains("Failed to retrieve book")));
    }
}
```


---

## Phase 9: Implementation Checklist & Rollout Plan

### 9.1 Implementation Checklist

**Phase 1: Logging Framework Setup** ✓
- [ ] Create logback-spring.xml configuration
- [ ] Add application-dev.properties
- [ ] Add application-prod.properties
- [ ] Update .gitignore for log files
- [ ] Test logging output in different profiles

**Phase 2: Custom Exception Classes** ✓
- [ ] Create BookServiceException base class
- [ ] Create ElasticsearchOperationException
- [ ] Create BookRetrievalException
- [ ] Create BookDeletionException
- [ ] Create SearchOperationException

**Phase 3: Fix Empty Catch Blocks** ✓
- [ ] Add SLF4J logger to DefaultBookService
- [ ] Fix getById() method
- [ ] Fix getByIsbn() method
- [ ] Fix deleteAll() method
- [ ] Fix deleteById() method
- [ ] Fix searchBooks() method
- [ ] Update create() method with better logging

**Phase 4: Enhanced Exception Handler** ✓
- [ ] Create ErrorResponse DTO
- [ ] Update GlobalExceptionHandler with all exception types
- [ ] Add validation error handling
- [ ] Add generic exception fallback
- [ ] Test all exception handlers

**Phase 5: Structured Logging** ✓
- [ ] Create CorrelationIdFilter
- [ ] Update RequestInterceptor with MDC
- [ ] Create RequestLoggingFilter
- [ ] Configure filter order
- [ ] Test correlation IDs in logs

**Phase 6: Update Controllers** ✓
- [ ] Add logging to BookController
- [ ] Update SeedDataLoader with proper logging
- [ ] Remove System.out.println statements
- [ ] Add validation messages

**Phase 7: Environment Configuration** ✓
- [ ] Create environment-specific configs
- [ ] Configure log levels per environment
- [ ] Setup log rotation policies
- [ ] Configure async logging for production

**Phase 8: Testing** ✓
- [ ] Write GlobalExceptionHandler unit tests
- [ ] Write controller exception integration tests
- [ ] Write logging verification tests
- [ ] Test correlation ID propagation
- [ ] Test MDC context in multi-threaded scenarios

### 9.2 Rollout Strategy

**Week 1: Development Environment**
1. Implement Phase 1-3 (Logging + Exceptions + Fix Catch Blocks)
2. Test in local development environment
3. Review logs and adjust log levels
4. Code review with team

**Week 2: Testing & Refinement**
1. Implement Phase 4-6 (Exception Handler + Logging + Controllers)
2. Write comprehensive tests (Phase 8)
3. Run integration tests
4. Performance testing with async logging

**Week 3: Staging Deployment**
1. Implement Phase 7 (Environment configs)
2. Deploy to staging environment
3. Monitor logs and error rates
4. Validate correlation IDs across requests
5. Load testing

**Week 4: Production Deployment**
1. Final code review and approval
2. Deploy during low-traffic window
3. Monitor error logs closely for 24-48 hours
4. Document any issues and create runbook

### 9.3 Rollback Plan

If issues occur in production:

1. **Immediate Actions:**
   - Revert to previous deployment
   - Check error.log for root cause
   - Validate Elasticsearch connectivity

2. **Common Issues & Solutions:**
   - **High log volume:** Increase log level to WARN
   - **Performance degradation:** Disable RequestLoggingFilter
   - **Disk space issues:** Reduce log retention period

3. **Emergency Hotfix Process:**
   - Create hotfix branch
   - Fix critical issue
   - Fast-track testing
   - Deploy with approval


---

## Phase 10: Monitoring & Observability

### 10.1 Log Aggregation Setup

For production deployment, integrate with log aggregation tools:

**ELK Stack (Elasticsearch, Logback, Kibana):**
```xml
<!-- Add to pom.xml for Logstash encoder -->
<dependency>
    <groupId>net.logstash.logback</groupId>
    <artifactId>logstash-logback-encoder</artifactId>
    <version>7.4</version>
</dependency>
```

**Logback JSON Appender for ELK:**
```xml
<appender name="LOGSTASH" class="net.logstash.logback.appender.LogstashTcpSocketAppender">
    <destination>logstash-server:5000</destination>
    <encoder class="net.logstash.logback.encoder.LogstashEncoder">
        <customFields>{"application":"distributed-search"}</customFields>
    </encoder>
</appender>
```

### 10.2 Metrics and Alerts

**Key Metrics to Monitor:**
1. Error rate per endpoint
2. Exception count by type
3. Response time percentiles (p50, p95, p99)
4. Elasticsearch operation failures
5. Correlation ID tracking across services

**Recommended Alerts:**
- Error rate > 5% for 5 minutes
- BookRetrievalException > 10/minute
- ElasticsearchOperationException > 5/minute
- Response time p95 > 2 seconds

### 10.3 Dashboards

**Error Dashboard (Kibana/Grafana):**
- Error count by error code
- Top 10 error messages
- Error rate trend over time
- Tenant-wise error distribution

**Performance Dashboard:**
- Request throughput
- Response time by endpoint
- Elasticsearch query performance
- Cache hit rate

---

## Success Metrics

### Before Implementation (Current State)
- ❌ 5 empty catch blocks silently swallowing exceptions
- ❌ No structured logging
- ❌ No correlation IDs
- ❌ System.out.println for logging
- ❌ Limited exception handling (1 exception type)
- ❌ No error tracking or monitoring
- ❌ Debugging production issues: **impossible**

### After Implementation (Target State)
- ✅ All exceptions properly logged and handled
- ✅ Structured logging with SLF4J/Logback
- ✅ Correlation IDs for request tracing
- ✅ Comprehensive exception handling (8+ exception types)
- ✅ Standardized error responses
- ✅ Environment-specific log configurations
- ✅ Request/response logging
- ✅ Production-ready error monitoring
- ✅ Debugging production issues: **minutes instead of hours**

---

## Benefits & ROI

### Operational Benefits
1. **Faster Issue Resolution:** 80% reduction in MTTR (Mean Time To Resolve)
2. **Proactive Monitoring:** Detect issues before users report them
3. **Better User Experience:** Clear, consistent error messages
4. **Audit Trail:** Complete request/response logging for compliance
5. **Performance Insights:** Identify slow operations and bottlenecks

### Development Benefits
1. **Easier Debugging:** Correlation IDs trace requests across system
2. **Better Testing:** Comprehensive exception test coverage
3. **Code Quality:** Eliminates anti-patterns (empty catch blocks)
4. **Maintainability:** Standardized error handling patterns
5. **Confidence:** Clear understanding of failure scenarios

### Business Benefits
1. **Reduced Downtime:** Faster issue detection and resolution
2. **Cost Savings:** Less time spent debugging production issues
3. **Reliability:** Better error handling = more stable system
4. **Compliance:** Proper audit logging for regulations
5. **Scalability:** Foundation for distributed tracing

---

## Estimated Effort Summary

| Phase | Task | Effort | Priority |
|-------|------|--------|----------|
| 1 | Logging Framework Setup | 2 hours | P0 |
| 2 | Custom Exception Classes | 1.5 hours | P0 |
| 3 | Fix Empty Catch Blocks | 3 hours | P0 |
| 4 | Enhanced Exception Handler | 2 hours | P0 |
| 5 | Structured Logging (Correlation IDs) | 2.5 hours | P0 |
| 6 | Update Controllers | 1.5 hours | P0 |
| 7 | Environment Configuration | 1 hour | P0 |
| 8 | Testing | 2.5 hours | P0 |
| **Total** | | **16 hours** | |

**Additional Time for Deployment & Monitoring:**
- Code review: 2 hours
- Staging deployment & validation: 2 hours
- Production deployment: 1 hour
- Monitoring & refinement: 2 hours

**Grand Total: 23 hours (~3 days)**

---

## Dependencies & Prerequisites

### Technical Dependencies
- ✅ SLF4J (already included via spring-boot-starter-logging)
- ✅ Logback (already included)
- ✅ Spring Boot 3.2.1 (already using)
- ✅ Java 17 (already using)

### Team Dependencies
- Code review approval from team lead
- Staging environment access
- Production deployment approval
- DevOps support for log aggregation setup

### External Dependencies
- None (all changes are internal)

---

## Risk Assessment

| Risk | Impact | Probability | Mitigation |
|------|--------|-------------|------------|
| Performance degradation from logging | Medium | Low | Use async appenders, test under load |
| Disk space issues from log files | Medium | Medium | Configure log rotation, monitor disk usage |
| Breaking changes in error responses | High | Low | Maintain backward compatibility, version API |
| Missing exceptions in testing | Medium | Medium | Comprehensive test coverage, code review |
| Production issues during rollout | High | Low | Gradual rollout, robust rollback plan |

---

## Next Steps

1. **Review this plan** with the development team
2. **Get approval** from tech lead and stakeholders
3. **Create JIRA tickets** for each phase
4. **Schedule implementation** across sprint(s)
5. **Begin Phase 1** - Logging framework setup

---

## References & Resources

### Documentation
- [SLF4J Documentation](https://www.slf4j.org/manual.html)
- [Logback Configuration](https://logback.qos.ch/manual/configuration.html)
- [Spring Boot Logging](https://docs.spring.io/spring-boot/docs/current/reference/html/features.html#features.logging)
- [MDC for Correlation IDs](https://www.baeldung.com/mdc-in-log4j-2-logback)

### Best Practices
- [12-Factor App: Logs](https://12factor.net/logs)
- [Google SRE: Monitoring Distributed Systems](https://sre.google/sre-book/monitoring-distributed-systems/)
- [Exception Handling Best Practices](https://www.baeldung.com/exception-handling-for-rest-with-spring)

---

## Appendix: Quick Reference

### Log Levels Usage Guide
- **ERROR:** Production failures requiring immediate attention
- **WARN:** Potential issues that don't stop operation
- **INFO:** Important business events (create, delete, etc.)
- **DEBUG:** Detailed information for troubleshooting
- **TRACE:** Very detailed, usually only in development

### Error Code Convention
- `BOOK_*`: Book-related errors
- `ES_*`: Elasticsearch operation errors
- `TENANT_*`: Tenant-related errors
- `VALIDATION_*`: Input validation errors
- `INTERNAL_*`: Unexpected system errors

### Correlation ID Best Practices
- Generate UUID if not provided by client
- Include in all log statements via MDC
- Return in response headers
- Use for distributed tracing across microservices

---

**Document Version:** 1.0  
**Created:** 2026-01-18  
**Author:** Development Team  
**Status:** Ready for Implementation

