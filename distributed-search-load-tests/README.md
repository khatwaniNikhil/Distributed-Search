# Distributed Search - Gatling Load Tests

This module contains comprehensive load tests for both the Read and Write services using Gatling.

## Prerequisites

- Java 17 or higher
- Maven 3.6 or higher
- Read Service running on http://localhost:8081
- Write Service running on http://localhost:8082
- Elasticsearch clusters running (tenant1 on 9201, tenant2 on 9202)

## Quick Start

### 1. Run Read Service Load Test

```bash
cd distributed-search-load-tests
./run-read-load-test.sh
```

### 2. Run Write Service Load Test

```bash
cd distributed-search-load-tests
./run-write-load-test.sh
```

## Configuration

You can customize the load tests using environment variables:

```bash
# Read Service Load Test
BASE_URL=http://localhost:8081 \
TENANT=tenant1 \
USERS=100 \
DURATION=120 \
./run-read-load-test.sh

# Write Service Load Test
BASE_URL=http://localhost:8082 \
TENANT=tenant2 \
USERS=20 \
DURATION=90 \
./run-write-load-test.sh
```

### Configuration Parameters

| Parameter | Description | Default | Read Test | Write Test |
|-----------|-------------|---------|-----------|------------|
| BASE_URL | Service endpoint | localhost:8081/8082 | ✓ | ✓ |
| TENANT | Tenant ID (tenant1/tenant2) | tenant1 | ✓ | ✓ |
| USERS | Number of concurrent users | 50/10 | ✓ | ✓ |
| DURATION | Test duration in seconds | 60 | ✓ | ✓ |

## Test Scenarios

### Read Service Load Test

The read service load test includes 7 different scenarios:

1. **Full Text Search** - Standard search across title and author fields
   - Load: 50 concurrent users
   - Assertion: Response time < 2000ms

2. **Fuzzy Search** - Approximate title matching with typo tolerance
   - Load: 16 concurrent users (33% of main load)
   - Assertion: Response time < 2000ms

3. **Get Facets** - Retrieve aggregated facet counts
   - Load: 25 concurrent users (50% of main load)
   - Assertion: Response time < 1500ms

4. **Faceted Search with Filters** - Search with genre and rating filters
   - Load: 12 concurrent users (25% of main load)
   - Assertion: Response time < 2000ms

5. **Mixed Read Operations** - Realistic user behavior (search → get by ID → facets)
   - Load: 25 concurrent users
   - Simulates real user navigation patterns

6. **High Throughput Search** - Burst load testing
   - Load: 25 users hitting system simultaneously
   - Tests system under sudden spike

7. **Cache Performance Test** - Validates caching effectiveness
   - Load: 10 concurrent users
   - Measures cache hit vs cache miss performance

**Total Concurrent Load**: ~163 virtual users at peak

### Write Service Load Test

The write service load test includes 3 different scenarios:

1. **Create Books** - Continuous book creation
   - Load: 10 concurrent users
   - Generates random book data with unique ISBNs

2. **Create and Delete Books** - Full lifecycle testing
   - Load: 5 concurrent users
   - Creates a book, waits, then deletes it

3. **Mixed Write Operations** - Random mix of operations
   - Load: 5 concurrent users
   - 70% create only, 30% create + delete

**Total Concurrent Load**: 20 virtual users at peak

## Test Data

### Read Test Data
- Search queries: "gatsby", "orwell", "1984", "fiction", "kill", "dune", "herbert", "lee"
- Fuzzy queries: "gats", "orwel", "kil", "dun", "herb"
- Genres: FICTION, SCIFI, MYSTERY, ROMANCE
- Ratings: ONE, TWO, THREE

### Write Test Data
- Randomly generated books with:
  - Unique ISBNs (978-XXXXXXXXX format)
  - Random titles from prefix + suffix combinations
  - Authors from a pool of 5 names
  - Random genres and ratings

## Performance Assertions

### Read Service
- **Max Response Time**: < 5000ms
- **Mean Response Time**: < 1000ms
- **Success Rate**: > 95%

### Write Service
- **Max Response Time**: < 5000ms
- **Success Rate**: > 95%

## Running Specific Scenarios

You can run tests directly with Maven:

```bash
# Read Service Test
mvn gatling:test \
  -Dgatling.simulationClass=com.nikhil.distributedsearch.loadtest.ReadServiceLoadTest \
  -DbaseUrl=http://localhost:8081 \
  -Dtenant=tenant1 \
  -Dusers=50 \
  -Dduration=60

# Write Service Test
mvn gatling:test \
  -Dgatling.simulationClass=com.nikhil.distributedsearch.loadtest.WriteServiceLoadTest \
  -DbaseUrl=http://localhost:8082 \
  -Dtenant=tenant1 \
  -Dusers=10 \
  -Dduration=60
```

## Viewing Results

After each test run, Gatling generates an HTML report:

```
distributed-search-load-tests/target/gatling/
├── readsserviceloadtest-YYYYMMDDHHMMSS/
│   └── index.html
└── writeserviceloadtest-YYYYMMDDHHMMSS/
    └── index.html
```

The reports include:
- **Global Statistics**: Request count, success rate, response times
- **Response Time Distribution**: Percentiles (50th, 75th, 95th, 99th)
- **Requests per Second**: Throughput over time
- **Response Time Percentiles**: Performance over time
- **Active Users**: Concurrent user count over time

## Interpreting Results

### Key Metrics

1. **Response Time Percentiles**
   - **50th percentile**: Median response time
   - **95th percentile**: 95% of requests faster than this
   - **99th percentile**: 99% of requests faster than this
   - **Max**: Slowest request

2. **Throughput**
   - **Requests/sec**: Number of requests handled per second
   - Higher is better for sustained load

3. **Success Rate**
   - Percentage of successful requests (2xx/3xx status codes)
   - Should be > 95% for production readiness

4. **Active Users**
   - Number of concurrent virtual users over time
   - Shows ramp-up pattern

### Performance Benchmarks

Expected performance on standard hardware (4 CPU, 8GB RAM):

#### Read Service
- **Search Operations**: 200-500 req/sec
- **Median Response Time**: 50-200ms
- **95th Percentile**: 500-1000ms
- **Cache Hit Rate**: > 80% for repeated queries

#### Write Service
- **Create Operations**: 50-100 req/sec
- **Median Response Time**: 100-300ms
- **95th Percentile**: 500-1500ms
- **Success Rate**: > 98%

## Troubleshooting

### Common Issues

1. **Connection Refused**
   ```
   Solution: Ensure services are running on the specified ports
   Check: curl http://localhost:8081/actuator/health
   ```

2. **Rate Limiting Errors (429)**
   ```
   Solution: Reduce USERS or increase rate limit in TenantRateLimitConfig
   Current limit: 100 requests/minute per tenant
   ```

3. **Out of Memory**
   ```
   Solution: Increase JVM heap size
   export MAVEN_OPTS="-Xmx2g"
   ```

4. **Compilation Errors**
   ```
   Solution: Ensure correct Scala and Gatling versions
   mvn clean compile
   ```

## Cleaning Up Test Data

After write tests, you may want to clean up test data:

```bash
# Delete all books for tenant1
curl -X POST "http://localhost:9201/books/_delete_by_query?refresh=true" \
  -H "Content-Type: application/json" \
  -d '{"query": {"match_all": {}}}'

# Delete all books for tenant2
curl -X POST "http://localhost:9202/books/_delete_by_query?refresh=true" \
  -H "Content-Type: application/json" \
  -d '{"query": {"match_all": {}}}'
```

## Advanced Usage

### Custom Load Profiles

Edit the Scala files to customize load profiles:

```scala
// Constant load
constantUsersPerSec(10).during(60.seconds)

// Ramp up
rampUsers(100).during(60.seconds)

// Spike test
nothingFor(10.seconds),
atOnceUsers(100),
nothingFor(30.seconds)

// Stress test
rampUsersPerSec(1).to(100).during(5.minutes)
```

### Adding Custom Scenarios

1. Edit the Scala test file
2. Add your scenario:
```scala
val myScenario = scenario("My Test")
  .exec(http("My Request")
    .get("/v1/books/search?q=test")
    .check(status.is(200)))
```
3. Add to setUp():
```scala
setUp(
  myScenario.inject(rampUsers(10).during(30.seconds))
).protocols(httpProtocol)
```

## CI/CD Integration

Run tests in CI/CD pipeline:

```bash
# Non-interactive mode
export MAVEN_OPTS="-Xmx2g"
mvn clean gatling:test -Dgatling.simulationClass=...

# Check exit code
if [ $? -ne 0 ]; then
  echo "Performance test failed"
  exit 1
fi
```

## Support

For issues or questions:
1. Check Gatling documentation: https://gatling.io/docs
2. Review test logs in `target/gatling/*.log`
3. Examine service logs for errors

## License

Same as parent project.
