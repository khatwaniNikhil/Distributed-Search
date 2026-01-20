#!/bin/bash
# Simplified Smoke Tests for Blue-Green Deployment

# Don't exit on error, we want to show all test results
set +e

# Colors
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

# Service URLs
READ_URL="${READ_SERVICE_URL:-http://127.0.0.1:8081}"
WRITE_URL="${WRITE_SERVICE_URL:-http://127.0.0.1:8082}"

passed=0
failed=0

# Test function
test_check() {
    if [ $1 -eq 0 ]; then
        echo -e "${GREEN}✓${NC} $2"
        ((passed++))
    else
        echo -e "${RED}✗${NC} $2"
        ((failed++))
    fi
}

echo "Running Smoke Tests..."
echo ""

# Test 1: Read Service Health
if curl -4 -s -m 10 "${READ_URL}/actuator/health" 2>/dev/null | grep -q "UP"; then
    test_check 0 "Read Service"
else
    test_check 1 "Read Service"
fi

# Test 2: Write Service Health
if curl -4 -s -m 10 "${WRITE_URL}/actuator/health" 2>/dev/null | grep -q "UP"; then
    test_check 0 "Write Service"
else
    test_check 1 "Write Service"
fi

# Test 3: Create Book
TEST_ISBN="TEST-$(date +%s)"
CREATE_RESPONSE=$(curl -4 -s -m 10 -X POST "${WRITE_URL}/v1/books" \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: tenant1" \
  -d "{\"isbn\":\"$TEST_ISBN\",\"title\":\"Test\",\"authorName\":\"Author\",\"genre\":\"FICTION\"}")

if echo "$CREATE_RESPONSE" | grep -q "successfully"; then
    test_check 0 "Create Book"
else
    test_check 1 "Create Book"
fi

# Test 4: Search Book
if [ $passed -eq 3 ]; then
    sleep 3  # Wait for indexing
    if curl -4 -s -m 10 "${READ_URL}/v1/books/search?q=${TEST_ISBN}" \
      -H "X-Tenant-ID: tenant1" | grep -q "$TEST_ISBN"; then
        test_check 0 "Search Book"
    else
        test_check 1 "Search Book"
    fi
    
    # Test 5: Delete Book
    if curl -4 -s -m 10 -X DELETE "${WRITE_URL}/v1/books/${TEST_ISBN}" \
      -H "X-Tenant-ID: tenant1" | grep -q "successfully"; then
        test_check 0 "Delete Book"
    else
        test_check 1 "Delete Book"
    fi
fi

# Summary
echo ""
echo "Results: ${GREEN}$passed passed${NC}, ${RED}$failed failed${NC}"

if [ $failed -eq 0 ]; then
    echo -e "${GREEN}✓ All tests passed!${NC}"
    exit 0
else
    echo -e "${RED}✗ Some tests failed${NC}"
    exit 1
fi
