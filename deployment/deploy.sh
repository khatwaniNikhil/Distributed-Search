#!/bin/bash
# Enhanced Blue-Green Deployment Script
# Commands: start, switch, stop, status

# Only exit on error for non-status commands
if [ "${1:-help}" != "status" ]; then
    set -e
fi

# Enable Docker BuildKit for improved caching and build performance
export DOCKER_BUILDKIT=1
export COMPOSE_DOCKER_CLI_BUILD=1

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# URLs
HAPROXY_STATS_URL="http://127.0.0.1:8080/stats"
READ_URL="http://127.0.0.1:8081"
WRITE_URL="http://127.0.0.1:8082"
ES01_URL="http://127.0.0.1:9200"
ES02_URL="http://127.0.0.1:9201"

# Function to check service health
check_service_health() {
    local service_url=$1
    local service_name=$2
    
    if curl -s -f -m 5 "${service_url}/actuator/health" > /dev/null 2>&1; then
        echo -e "${GREEN}✓${NC} ${service_name} is healthy"
        return 0
    else
        echo -e "${RED}✗${NC} ${service_name} is not responding"
        return 1
    fi
}

# Function to check Elasticsearch health
check_elasticsearch_health() {
    local container_name=$1
    local es_name=$2
    
    if docker ps --format '{{.Names}}' | grep -q "^${container_name}$"; then
        # Check container health status
        local container_health=$(timeout 3 docker inspect --format='{{.State.Health.Status}}' "${container_name}" 2>/dev/null || echo "unknown")
        
        # Get cluster info from within the container with timeout
        local health_info=$(timeout 5 docker exec "${container_name}" curl -s -m 3 http://localhost:9200/_cluster/health 2>/dev/null || echo "")
        
        if [ -n "$health_info" ] && echo "$health_info" | grep -q "cluster_name"; then
            local health_status=$(echo "$health_info" | grep -o '"status":"[^"]*"' | cut -d'"' -f4)
            local cluster_name=$(echo "$health_info" | grep -o '"cluster_name":"[^"]*"' | cut -d'"' -f4)
            
            if [ "$health_status" = "green" ]; then
                echo -e "${GREEN}✓${NC} ${es_name} (${cluster_name}): ${GREEN}${health_status}${NC}"
            elif [ "$health_status" = "yellow" ]; then
                echo -e "${YELLOW}✓${NC} ${es_name} (${cluster_name}): ${YELLOW}${health_status}${NC}"
            else
                echo -e "${RED}✗${NC} ${es_name} (${cluster_name}): ${RED}${health_status}${NC}"
            fi
        else
            if [ "$container_health" = "healthy" ]; then
                echo -e "${GREEN}✓${NC} ${es_name}: ${GREEN}healthy${NC}"
            else
                echo -e "${YELLOW}⚠${NC} ${es_name}: container running but health check failed"
            fi
        fi
        return 0
    else
        echo -e "${RED}✗${NC} ${es_name} is not running"
        return 1
    fi
}

# Function to check container status
check_container_status() {
    local container_name=$1
    local env_color=$2
    
    if docker ps --format '{{.Names}}' | grep -q "^${container_name}$"; then
        local status=$(docker inspect --format='{{.State.Health.Status}}' "${container_name}" 2>/dev/null || echo "unknown")
        if [ "$status" = "healthy" ]; then
            echo -e "${env_color}●${NC} ${container_name}: ${GREEN}running (healthy)${NC}"
            return 0
        elif [ "$status" = "unhealthy" ]; then
            echo -e "${env_color}●${NC} ${container_name}: ${RED}running (unhealthy)${NC}"
            return 1
        else
            echo -e "${env_color}●${NC} ${container_name}: ${YELLOW}running (starting...)${NC}"
            return 0
        fi
    else
        echo -e "${env_color}○${NC} ${container_name}: ${RED}stopped${NC}"
        return 1
    fi
}

# Function to display status
show_status() {
    echo ""
    echo "════════════════════════════════════════════════════════════"
    echo "  Distributed Search - Blue-Green Deployment Status"
    echo "════════════════════════════════════════════════════════════"
    echo ""
    
    # Infrastructure Services
    echo "📦 Infrastructure Services:"
    check_container_status "distributed-search-haproxy" "${YELLOW}"
    echo ""
    
    # Elasticsearch Health
    echo "💾 Elasticsearch Clusters:"
    check_elasticsearch_health "distributed-search-es01" "ES Cluster 1 (tenant1)"
    check_elasticsearch_health "distributed-search-es02" "ES Cluster 2 (tenant2)"
    echo ""
    
    # Blue Environment
    echo "🔵 Blue Environment:"
    local blue_running=false
    if check_container_status "distributed-search-read-blue" "${BLUE}"; then
        blue_running=true
    fi
    if check_container_status "distributed-search-write-blue" "${BLUE}"; then
        blue_running=true
    fi
    echo ""
    
    # Green Environment
    echo "🟢 Green Environment:"
    local green_running=false
    if check_container_status "distributed-search-read-green" "${GREEN}"; then
        green_running=true
    fi
    if check_container_status "distributed-search-write-green" "${GREEN}"; then
        green_running=true
    fi
    echo ""
    
    # Service Health Checks
    echo "🏥 Service Health Checks:"
    if $blue_running || $green_running; then
        check_service_health "${READ_URL}" "Read Service (via HAProxy)"
        check_service_health "${WRITE_URL}" "Write Service (via HAProxy)"
    else
        echo -e "${YELLOW}⚠${NC}  No blue or green services running"
    fi
    echo ""
    
    # Active Environment
    echo "🎯 Active Environment:"
    if $blue_running && $green_running; then
        echo -e "   ${YELLOW}Both blue and green are running${NC} (deployment in progress)"
    elif $blue_running; then
        echo -e "   ${BLUE}Blue${NC} is active"
    elif $green_running; then
        echo -e "   ${GREEN}Green${NC} is active"
    else
        echo -e "   ${RED}No environment is active${NC}"
    fi
    echo ""
    
    # URLs
    echo "🔗 Service URLs:"
    echo "   • Read:     ${READ_URL}"
    echo "   • Write:    ${WRITE_URL}"
    echo "   • HAProxy:  ${HAPROXY_STATS_URL}"
    echo ""
    echo "════════════════════════════════════════════════════════════"
}

case "${1:-help}" in
    start)
        ENV="${2:-green}"
        
        if [ "$ENV" != "blue" ] && [ "$ENV" != "green" ]; then
            echo -e "${RED}Error: Environment must be 'blue' or 'green'${NC}"
            echo "Usage: ./deployment/deploy.sh start [blue|green]"
            exit 1
        fi
        
        if [ "$ENV" = "blue" ]; then
            echo -e "🔵 Starting Distributed Search (${BLUE}blue${NC} environment)..."
            docker compose -f deployment/docker-compose.yml --profile blue up -d --build
        else
            echo -e "🟢 Starting Distributed Search (${GREEN}green${NC} environment)..."
            docker compose -f deployment/docker-compose.yml --profile green up -d --build
        fi
        
        echo ""
        echo "⏳ Waiting for services to start..."
        sleep 20
        
        echo "⏳ Waiting for health checks to complete..."
        sleep 10
        
        show_status
        ;;
        
    switch)
        echo "🔄 Switching environments (zero downtime)..."
        
        # Start both environments
        docker compose -f deployment/docker-compose.yml --profile blue --profile green up -d --build
        
        # Wait for health
        echo "⏳ Waiting 30 seconds for health checks..."
        sleep 30
        
        # Run smoke tests
        if [ -f "./deployment/smoke-tests.sh" ]; then
            echo "🧪 Running smoke tests..."
            chmod +x ./deployment/smoke-tests.sh
            ./deployment/smoke-tests.sh || echo "⚠️  Some tests failed, but continuing..."
        fi
        
        # Determine which environment is active and switch
        if docker compose -f deployment/docker-compose.yml ps | grep -q "read-service-green.*Up"; then
            echo "🔵 Switching to blue..."
            docker compose -f deployment/docker-compose.yml stop read-service-green write-service-green
            docker compose -f deployment/docker-compose.yml rm -f read-service-green write-service-green
            echo "✅ Blue is now active"
        else
            echo "🟢 Switching to green..."
            docker compose -f deployment/docker-compose.yml stop read-service-blue write-service-blue
            docker compose -f deployment/docker-compose.yml rm -f read-service-blue write-service-blue
            echo "✅ Green is now active"
        fi
        
        echo ""
        show_status
        ;;
        
    stop)
        echo "🛑 Stopping all services..."
        docker compose -f deployment/docker-compose.yml --profile blue --profile green down
        echo "✅ Stopped"
        ;;
    
    status)
        show_status
        ;;
        
    *)
        echo "Enhanced Blue-Green Deployment"
        echo ""
        echo "Usage: ./deployment/deploy.sh [COMMAND] [OPTIONS]"
        echo ""
        echo "Commands:"
        echo "  start [blue|green]  - Start specific environment (default: green)"
        echo "  switch              - Switch blue/green (zero downtime)"
        echo "  stop                - Stop all services"
        echo "  status              - Show current deployment status"
        echo ""
        echo "Examples:"
        echo "  ./deployment/deploy.sh start blue    # Start blue environment"
        echo "  ./deployment/deploy.sh start green   # Start green environment"
        echo "  ./deployment/deploy.sh start         # Start green environment (default)"
        echo "  ./deployment/deploy.sh switch        # Switch active environment"
        echo "  ./deployment/deploy.sh status        # Check status"
        echo "  ./deployment/deploy.sh stop          # Stop all services"
        ;;
esac
