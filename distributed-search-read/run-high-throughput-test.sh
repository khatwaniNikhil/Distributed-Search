#!/bin/bash

# Distributed Search - High Throughput Load Test Script
# Targets specific requests per second (RPS)

set -e

# Colors for output
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m' # No Color

echo -e "${GREEN}========================================${NC}"
echo -e "${GREEN}High Throughput Load Test${NC}"
echo -e "${GREEN}========================================${NC}"

# Default values
BASE_URL="${BASE_URL:-http://localhost:8081}"
TENANT="${TENANT:-tenant1}"
RPS="${RPS:-100}"
DURATION="${DURATION:-60}"

echo ""
echo -e "${YELLOW}Configuration:${NC}"
echo -e "  Base URL: ${BASE_URL}"
echo -e "  Tenant: ${TENANT}"
echo -e "  Target RPS: ${RPS}"
echo -e "  Duration: ${DURATION} seconds"
echo ""

# Check if read service is running
echo -e "${YELLOW}Checking if Read Service is running...${NC}"
if curl -s -f "${BASE_URL}/actuator/health" > /dev/null; then
    echo -e "${GREEN}✓ Read Service is running${NC}"
else
    echo -e "${RED}✗ Read Service is not running at ${BASE_URL}${NC}"
    echo -e "${RED}Please start the service before running load tests${NC}"
    exit 1
fi

echo ""
echo -e "${YELLOW}Starting High Throughput Load Test...${NC}"
echo ""

# Run Gatling test
cd "$(dirname "$0")"
mvn gatling:test \
    -Dgatling.simulationClass=com.nikhil.distributedsearch.read.loadtest.HighThroughputTest \
    -DbaseUrl="${BASE_URL}" \
    -Dtenant="${TENANT}" \
    -Drps="${RPS}" \
    -Dduration="${DURATION}"

# Check if test succeeded
if [ $? -eq 0 ]; then
    echo ""
    echo -e "${GREEN}========================================${NC}"
    echo -e "${GREEN}Load Test Completed Successfully!${NC}"
    echo -e "${GREEN}========================================${NC}"
    echo ""
    echo -e "${YELLOW}View detailed report at:${NC}"
    LATEST_REPORT=$(find target/gatling -name "index.html" | sort -r | head -1)
    echo -e "  file://$(pwd)/${LATEST_REPORT}"
    echo ""
else
    echo ""
    echo -e "${RED}========================================${NC}"
    echo -e "${RED}Load Test Failed!${NC}"
    echo -e "${RED}========================================${NC}"
    exit 1
fi
