#!/bin/bash

# Distributed Search - Write Service Load Test Script
# This script runs Gatling load tests against the Write Service

set -e

# Colors for output
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m' # No Color

echo -e "${GREEN}========================================${NC}"
echo -e "${GREEN}Write Service Load Test${NC}"
echo -e "${GREEN}========================================${NC}"

# Default values
BASE_URL="${BASE_URL:-http://localhost:8082}"
TENANT="${TENANT:-tenant1}"
USERS="${USERS:-10}"
DURATION="${DURATION:-60}"

echo ""
echo -e "${YELLOW}Configuration:${NC}"
echo -e "  Base URL: ${BASE_URL}"
echo -e "  Tenant: ${TENANT}"
echo -e "  Concurrent Users: ${USERS}"
echo -e "  Duration: ${DURATION} seconds"
echo ""

# Check if write service is running
echo -e "${YELLOW}Checking if Write Service is running...${NC}"
if curl -s -f "${BASE_URL}/actuator/health" > /dev/null; then
    echo -e "${GREEN}✓ Write Service is running${NC}"
else
    echo -e "${RED}✗ Write Service is not running at ${BASE_URL}${NC}"
    echo -e "${RED}Please start the service before running load tests${NC}"
    exit 1
fi

# Warning about data generation
echo ""
echo -e "${YELLOW}⚠ WARNING:${NC}"
echo -e "  This test will create many books in the system."
echo -e "  Consider cleaning up test data after the test completes."
echo ""
read -p "Continue? (y/n) " -n 1 -r
echo
if [[ ! $REPLY =~ ^[Yy]$ ]]; then
    echo -e "${RED}Load test cancelled${NC}"
    exit 0
fi

echo ""
echo -e "${YELLOW}Starting Gatling Load Test...${NC}"
echo ""

# Run Gatling test
cd "$(dirname "$0")"
mvn gatling:test \
    -Dgatling.simulationClass=com.nikhil.distributedsearch.loadtest.WriteServiceLoadTest \
    -DbaseUrl="${BASE_URL}" \
    -Dtenant="${TENANT}" \
    -Dusers="${USERS}" \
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
