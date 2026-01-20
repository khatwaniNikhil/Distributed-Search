# Distributed Search

## 🚀 Quick Start

### Start a specific environment:
```bash
./deploy.sh start blue     # Start blue environment
./deploy.sh start green    # Start green environment (default)
./deploy.sh start          # Start green environment
```

### Check deployment status:
```bash
./deploy.sh status         # Shows all services, health, and active environment
```

### Blue-green deployment (zero downtime):
```bash
./deploy.sh switch         # Switch between blue and green
```

### Stop all services:
```bash
./deploy.sh stop
```

**Services:**
- Read: http://127.0.0.1:8081
- Write: http://127.0.0.1:8082
- HAProxy Stats: http://127.0.0.1:8080/stats

---


## 🏗️ Architecture
```
HAProxy (8080) → Read (8081) + Write (8082) → Elasticsearch
```

- **Blue:** read-service-blue + write-service-blue
- **Green:** read-service-green + write-service-green
- **Shared:** HAProxy + Elasticsearch (2 clusters)

---

## 📁 Project Structure

```
distributed-search/
├── docker-compose.yml     # All configuration
├── deploy.sh              # 3 commands
├── smoke-tests.sh         # Testing
└── README.md              # This file
```

### Check status
```bash
docker compose ps
docker compose logs -f
```

## 📚 API Documentation

- Read: http://127.0.0.1:8081/swagger-ui/index.html
- Write: http://127.0.0.1:8082/swagger-ui/index.html

---

## 📖 API Examples

### Read Service

**Health Check**
```bash
curl -4 http://127.0.0.1:8081/actuator/health
```
```json
{
  "status": "UP",
  "components": {
    "diskSpace": {"status": "UP"},
    "multiElasticsearch": {
      "status": "UP",
      "details": {"tenant1": "UP", "tenant2": "UP"}
    },
    "ping": {"status": "UP"}
  }
}
```

**Search Books**
```bash
curl -4 http://127.0.0.1:8081/v1/books/search?q=DEMO-001 \
  -H "X-Tenant-ID: tenant1"
```
```json
{
  "success": true,
  "message": "Found 1 books matching query",
  "data": {
    "books": [{
      "id": "DEMO-001",
      "title": "Sample Book",
      "authorName": "John Doe",
      "isbn": "DEMO-001",
      "genre": "FICTION"
    }],
    "totalResults": 1
  }
}
```

### Write Service

**Health Check**
```bash
curl -4 http://127.0.0.1:8082/actuator/health
```
```json
{
  "status": "UP",
  "components": {
    "diskSpace": {"status": "UP"},
    "multiElasticsearch": {
      "status": "UP",
      "details": {"tenant1": "UP", "tenant2": "UP"}
    },
    "ping": {"status": "UP"}
  }
}
```

**Create Book**
```bash
curl -4 -X POST http://127.0.0.1:8082/v1/books \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: tenant1" \
  -d '{
    "isbn": "DEMO-001",
    "title": "Sample Book",
    "authorName": "John Doe",
    "genre": "FICTION"
  }'
```
```json
{
  "success": true,
  "message": "Book created successfully",
  "data": {
    "isbn": "DEMO-001",
    "title": "Sample Book",
    "authorName": "John Doe",
    "genre": "FICTION"
  }
}
```

**Delete Book**
```bash
curl -4 -X DELETE http://127.0.0.1:8082/v1/books/DEMO-001 \
  -H "X-Tenant-ID: tenant1"
```
```json
{
  "success": true,
  "message": "Book deleted successfully"
}
```

---

## 🚦 Tenant-Specific Rate Limiting

The system implements per-tenant rate limiting to ensure fair resource usage across tenants. Each tenant has an independent rate limit of **20 requests per second**.

### Rate Limit Configuration
- **Limit:** 20 requests per second per tenant
- **Scope:** Per tenant (isolated)
- **Implementation:** Token bucket algorithm (Bucket4j)
- **Response:** HTTP 429 (Too Many Requests)

### Test Rate Limiting

**Single tenant hitting rate limit:**
```bash
# Send rapid requests to exceed the limit (20+ requests in < 1 second)
for i in {1..25}; do
  curl -s -w "\nHTTP: %{http_code}\n" \
    -4 "http://127.0.0.1:8081/v1/books/search?q=test" \
    -H "X-Tenant-ID: tenant1"
done
```

**Expected Response (after 20 requests):**
```json
{
  "timestamp": [2026, 1, 20, 9, 22, 8, 690612065],
  "status": 429,
  "error": "Too Many Requests",
  "message": "Rate limit exceeded for tenant: tenant1",
  "errorCode": "RATE_LIMIT_EXCEEDED",
  "path": "/v1/books/search",
  "correlationId": "44912166-48c2-4123-98d8-7c27acf9e6a1"
}
```

### Test Tenant Isolation for Rate Limits

**Tenant 1 exceeds limit:**
```bash
# Exhaust tenant1's rate limit
for i in {1..25}; do
  curl -s -4 "http://127.0.0.1:8081/v1/books/search?q=test" \
    -H "X-Tenant-ID: tenant1" > /dev/null
done
```

**Tenant 2 still has full access (independent rate limit):**
```bash
# Tenant 2 should work fine despite tenant1 being rate limited
curl -4 "http://127.0.0.1:8081/v1/books/search?q=test" \
  -H "X-Tenant-ID: tenant2"
```

**Sample output showing successful tenant2 request:**
```json
{
  "success": true,
  "message": "Found 0 books matching query",
  "data": {
    "books": [],
    "totalResults": 0
  }
}
```

### Rate Limit Features
- ✅ **Per-tenant isolation:** Each tenant has independent rate limits
- ✅ **Automatic reset:** Limits refresh every second
- ✅ **Correlation ID tracking:** All rate limit errors include correlation IDs
- ✅ **Exempted endpoints:** Health checks, Swagger UI, and static resources are not rate limited

---

## 🔒 Multi-Tenant Isolation Testing

The system supports complete tenant isolation with separate Elasticsearch clusters.

### Test Tenant Isolation

**Step 1: Create a book in Tenant 1**
```bash
curl -4 -X POST http://127.0.0.1:8082/v1/books \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: tenant1" \
  -d '{
    "isbn": "TENANT1-BOOK-001",
    "title": "Tenant 1 Exclusive Book",
    "authorName": "Alice Johnson",
    "genre": "FICTION"
  }'
```

**Step 2: Create a book in Tenant 2**
```bash
curl -4 -X POST http://127.0.0.1:8082/v1/books \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: tenant2" \
  -d '{
    "isbn": "TENANT2-BOOK-001",
    "title": "Tenant 2 Exclusive Book",
    "authorName": "Bob Smith",
    "genre": "MYSTERY"
  }'
```

**Step 3: Search from Tenant 1 - Should only see Tenant 1 books**
```bash
# This will find the Tenant 1 book
curl -4 "http://127.0.0.1:8081/v1/books/search?q=TENANT1-BOOK-001" \
  -H "X-Tenant-ID: tenant1"

# This will NOT find the Tenant 2 book (isolated)
curl -4 "http://127.0.0.1:8081/v1/books/search?q=TENANT2-BOOK-001" \
  -H "X-Tenant-ID: tenant1"
```

**Step 4: Search from Tenant 2 - Should only see Tenant 2 books**
```bash
# This will find the Tenant 2 book
curl -4 "http://127.0.0.1:8081/v1/books/search?q=TENANT2-BOOK-001" \
  -H "X-Tenant-ID: tenant2"

# This will NOT find the Tenant 1 book (isolated)
curl -4 "http://127.0.0.1:8081/v1/books/search?q=TENANT1-BOOK-001" \
  -H "X-Tenant-ID: tenant2"
```

**Step 5: Verify complete isolation**
```bash
# Get all books from Tenant 1
curl -4 "http://127.0.0.1:8081/v1/books/search?q=*" \
  -H "X-Tenant-ID: tenant1" | jq '.data.totalResults'

# Get all books from Tenant 2
curl -4 "http://127.0.0.1:8081/v1/books/search?q=*" \
  -H "X-Tenant-ID: tenant2" | jq '.data.totalResults'
```

### Clean Up Test Data
```bash
# Delete from Tenant 1
curl -4 -X DELETE http://127.0.0.1:8082/v1/books/TENANT1-BOOK-001 \
  -H "X-Tenant-ID: tenant1"

# Delete from Tenant 2
curl -4 -X DELETE http://127.0.0.1:8082/v1/books/TENANT2-BOOK-001 \
  -H "X-Tenant-ID: tenant2"
```

### Valid Genre Values
```
FICTION, SCIFI, MYSTERY, ROMANCE
```

**Example with different genres:**
```bash
# SCIFI
curl -4 -X POST http://127.0.0.1:8082/v1/books \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: tenant1" \
  -d '{"isbn": "SCI-001", "title": "Space Odyssey", "authorName": "Arthur C. Clarke", "genre": "SCIFI"}'

# ROMANCE
curl -4 -X POST http://127.0.0.1:8082/v1/books \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: tenant2" \
  -d '{"isbn": "ROM-001", "title": "Love Story", "authorName": "Erich Segal", "genre": "ROMANCE"}'
```

---