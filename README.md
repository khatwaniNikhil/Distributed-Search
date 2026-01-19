# Distributed Search - Multi-Module CQRS Architecture

A Spring Boot multi-module application implementing CQRS pattern with distributed search using Elasticsearch, featuring multi-tenancy, rate limiting, and independent read/write services.

## Architecture

```
distributed-search-parent/
├── distributed-search-common/     # Shared: models, DTOs, configs, filters
├── distributed-search-read/       # Query service (Port 8081)
└── distributed-search-write/      # Command service (Port 8082)
```

**CQRS Pattern:** Separate read (GET) and write (POST/DELETE) services for independent scaling and deployment.

## Features

- **Multi-Module Maven** with clean separation of concerns
- **Multi-Tenant Architecture** with two isolated Elasticsearch clusters per tenant
- **Rate Limiting** (1000 req/sec per tenant - configurable)
- **Elasticsearch Integration** with full-text, fuzzy search and faceted search
- **Redis Caching** on read service for improved performance
- **Correlation IDs** for distributed tracing and request tracking
- **Health Checks** for all Elasticsearch clusters
- **Swagger UI** with interactive API documentation
- **Load Testing** with Gatling (Scala-based scenarios)

## Quick Start

### Prerequisites
- Java 17+
- Maven 3.8+
- Docker & Docker Compose

### 1. Start Infrastructure
```bash
docker compose up -d
```

This starts:
- Elasticsearch for tenant1 (port 9201)
- Elasticsearch for tenant2 (port 9202)
- Redis (port 6379)

### 2. Build Project
```bash
mvn clean install -DskipTests
```

### 3. Run Services

**Read Service (Port 8081):**
```bash
cd distributed-search-read
mvn spring-boot:run
```

**Write Service (Port 8082):**
```bash
cd distributed-search-write
mvn spring-boot:run
```

### 4. Access Swagger UI
- **Read Service:** http://localhost:8081/swagger-ui.html
- **Write Service:** http://localhost:8082/swagger-ui.html

## API Reference

**⚠️ All requests require `X-Tenant-ID` header:** `tenant1` or `tenant2`

### Write Service (Port 8082)

#### Create a Book
```bash
curl -X POST http://localhost:8082/v1/books \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: tenant1" \
  -d '{
    "title": "Effective Java",
    "authorName": "Joshua Bloch",
    "isbn": "978-0134685991",
    "genre": "SCIFI",
    "ratings": "THREE"
  }'
```

#### Delete a Book by ID
```bash
curl -X DELETE http://localhost:8082/v1/books/1 \
  -H "X-Tenant-ID: tenant1"
```

#### Delete All Books
```bash
curl -X DELETE http://localhost:8082/v1/books \
  -H "X-Tenant-ID: tenant1"
```

### Read Service (Port 8081)

#### Get Book by ID
```bash
curl http://localhost:8081/v1/books/1 \
  -H "X-Tenant-ID: tenant1"
```

#### Full-Text Search
```bash
curl "http://localhost:8081/v1/books/search?q=java" \
  -H "X-Tenant-ID: tenant1"
```

#### Fuzzy Search (handles typos)
```bash
curl "http://localhost:8081/v1/books/fuzzysearch?approxTitle=efective" \
  -H "X-Tenant-ID: tenant1"
```

#### Get Facets
```bash
curl "http://localhost:8081/v1/books/facets?text=java" \
  -H "X-Tenant-ID: tenant1"
```

#### Faceted Search with Filters
```bash
curl "http://localhost:8081/v1/books/facetedsearch?text=java&genres=FICTION&ratings=THREE" \
  -H "X-Tenant-ID: tenant1"
```

## API Endpoints

### Write Service (8082)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/v1/books` | Create a new book |
| DELETE | `/v1/books/{id}` | Delete book by ID |
| DELETE | `/v1/books` | Delete all books for tenant |

### Read Service (8081)
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/v1/books/{id}` | Get book by ID (cached) |
| GET | `/v1/books/search?q={query}` | Full-text search |
| GET | `/v1/books/fuzzysearch?approxTitle={title}` | Fuzzy search (typo-tolerant) |
| GET | `/v1/books/facets?text={query}` | Get facets (genres, ratings) |
| GET | `/v1/books/facetedsearch?text={query}&genres={genres}&ratings={ratings}` | Search with filters |

## Configuration

### Elasticsearch Clusters
- **tenant1:** http://localhost:9201
- **tenant2:** http://localhost:9202

### Application Profiles
- `dev` - Development mode with debug logging
- `prod` - Production mode with file-based logging

### Rate Limiting
Configured in `TenantRateLimitConfig.java`:
- Default: 100,000 requests/second per tenant
- Easily adjustable for different environments

## Load Testing

### High Throughput Read Test
```bash
cd distributed-search-read

# Test with 100 requests/second
RPS=100 DURATION=60 ./run-high-throughput-test.sh

# Or use the standard load test (realistic user behavior)
USERS=100 DURATION=60 ./run-load-test.sh
```

### High Throughput Write Test
```bash
cd distributed-search-write

# Test with 50 requests/second
RPS=50 DURATION=60 ./run-high-throughput-test.sh

# Or use the standard load test
USERS=50 DURATION=60 ./run-load-test.sh
```

### Load Test Results
- **Read Service:** [distributed-search-read/Read_LoadTest_Results.pdf](distributed-search-read/Read_LoadTest_Results.pdf)
- **Write Service:** [distributed-search-write/Write_LoadTest_Results.pdf](distributed-search-write/Write_LoadTest_Results.pdf)

### View Reports
After running load tests, view detailed HTML reports:
```bash
# Find the latest report
find distributed-search-read/target/gatling -name "index.html" | sort -r | head -1

# Serve with HTTP server
cd distributed-search-read/target/gatling/<report-directory>
python3 -m http.server 8888
```

Then open: http://localhost:8888/index.html

## Performance Benchmarks

Based on high-throughput load tests:

### Read Service
- **Throughput:** ~93 req/sec sustained (100 concurrent users)
- **Mean Response Time:** 1ms (with Redis caching)
- **95th Percentile:** 3ms
- **Success Rate:** 100%

### Write Service
- **Throughput:** ~46.5 req/sec sustained (50 concurrent users)
- **Mean Response Time:** 9ms (Elasticsearch indexing)
- **95th Percentile:** 14ms
- **Success Rate:** 100%

## Build & Test

```bash
# Build all modules
mvn clean install -DskipTests

# Run unit tests
mvn clean test

# Run integration tests
mvn clean verify

# Build specific module
mvn clean install -pl distributed-search-read -am
```

## Health Checks

Both services expose actuator endpoints:

```bash
# Read Service health
curl http://localhost:8081/actuator/health

# Write Service health
curl http://localhost:8082/actuator/health
```

Health checks include:
- Elasticsearch cluster connectivity for both tenants
- Redis connectivity (read service only)
- Disk space
- Application status

## Technology Stack

- **Spring Boot 3.x** - Application framework
- **Elasticsearch 8.x** - Distributed search and analytics
- **Redis** - Caching layer
- **Bucket4j** - Rate limiting
- **Gatling** - Load testing framework
- **Swagger/OpenAPI** - API documentation
- **Maven** - Build tool
- **Docker Compose** - Local infrastructure

## Project Structure

```
distributed-search/
├── distributed-search-common/        # Shared module
│   ├── config/                       # Configuration classes
│   ├── dto/                          # Data transfer objects
│   ├── exception/                    # Exception handlers
│   ├── filter/                       # Filters (tenant, rate limit, logging)
│   ├── health/                       # Health indicators
│   ├── model/                        # Domain models
│   └── service/                      # Shared services
├── distributed-search-read/          # Query service
│   ├── controller/                   # REST controllers
│   ├── service/                      # Business logic
│   ├── src/test/scala/               # Gatling load tests
│   └── LOAD_TESTING.md               # Load testing guide
├── distributed-search-write/         # Command service
│   ├── controller/                   # REST controllers
│   ├── service/                      # Business logic
│   ├── data/                         # Seed data loader
│   ├── src/test/scala/               # Gatling load tests
│   └── LOAD_TESTING.md               # Load testing guide
├── docker-compose.yml                # Infrastructure setup
└── pom.xml                           # Parent POM
```

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Run tests: `mvn clean verify`
5. Submit a pull request