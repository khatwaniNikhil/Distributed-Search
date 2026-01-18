# Distributed Search - Multi-Module CQRS Architecture

A Spring Boot multi-module application implementing CQRS pattern with distributed search using Elasticsearch, featuring multi-tenancy, rate limiting, and independent read/write services.

## Architecture

```
distributed-search-parent/
├── distributed-search-common/     # Shared: models, DTOs, configs, filters
├── distributed-search-read/       # Query service (Port 8080)
└── distributed-search-write/      # Command service (Port 8081)
```

**CQRS Pattern:** Separate read (GET) and write (POST/DELETE) services for independent scaling and deployment.

## Features

- **Multi-Module Maven** with clean separation
- **Multi-Tenant** with isolated data per tenant
- **Rate Limiting** (10 req/min per tenant)
- **Elasticsearch** with fuzzy search
- **Caching** on read service
- **Correlation IDs** for distributed tracing
- **Swagger UI** on both services

## Quick Start

### Start Elasticsearch
```bash
docker compose up -d
```

### Run Services
```bash
# Read Service (Port 8080)
cd distributed-search-read && mvn spring-boot:run

# Write Service (Port 8081)
cd distributed-search-write && mvn spring-boot:run
```

### Access
- Read Service: http://localhost:8080/swagger-ui.html
- Write Service: http://localhost:8081/swagger-ui.html

## API Examples

**All requests require `X-Tenant-ID` header:** `tenant1` or `tenant2`

### Write API Examples (Port 8081)

**Create a book:**
```bash
curl -X POST http://localhost:8081/v1/books \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: tenant1" \
  -d '{
    "title": "Effective Java",
    "authorName": "Joshua Bloch",
    "isbn": "978-0134685991"
  }'
```

**Delete a book by ID:**
```bash
curl -X DELETE http://localhost:8081/v1/books/1 \
  -H "X-Tenant-ID: tenant1"
```

**Delete all books:**
```bash
curl -X DELETE http://localhost:8081/v1/books \
  -H "X-Tenant-ID: tenant1"
```

### Read API Examples (Port 8080)

**Get a book by ID:**
```bash
curl http://localhost:8080/v1/books/1 \
  -H "X-Tenant-ID: tenant1"
```

**Search books:**
```bash
curl "http://localhost:8080/v1/books/search?q=java" \
  -H "X-Tenant-ID: tenant1"
```

**Fuzzy search (handles typos):**
```bash
curl "http://localhost:8080/v1/books/fuzzysearch?approxTitle=efective" \
  -H "X-Tenant-ID: tenant1"
```

## API Endpoints

### Write Service (8081)
- `POST /v1/books` - Create book
- `DELETE /v1/books/{id}` - Delete book
- `DELETE /v1/books` - Delete all books

### Read Service (8080)
- `GET /v1/books/{id}` - Get book by ID
- `GET /v1/books/search?q=` - Search books
- `GET /v1/books/fuzzysearch?approxTitle=` - Fuzzy search

## Configuration

**Elasticsearch:**
- tenant1: http://localhost:9201
- tenant2: http://localhost:9202

**Profiles:**
- `dev` - Debug logging
- `prod` - File logging

## Build & Test

```bash
mvn clean install -DskipTests  # Build all modules
mvn clean test                  # Run tests
```
