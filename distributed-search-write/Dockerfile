# Multi-stage build for Write Service
# syntax=docker/dockerfile:1.4
FROM maven:3.9.5-eclipse-temurin-17-alpine AS builder

WORKDIR /app

# Copy parent pom and all module poms first (these change less frequently)
COPY pom.xml .
COPY distributed-search-common/pom.xml ./distributed-search-common/
COPY distributed-search-read/pom.xml ./distributed-search-read/
COPY distributed-search-write/pom.xml ./distributed-search-write/

# Create dummy source directories to satisfy Maven structure
RUN mkdir -p distributed-search-common/src/main/java && \
    mkdir -p distributed-search-write/src/main/java

# Download dependencies using cache mount (this layer will be cached if POMs don't change)
# BuildKit cache mount keeps the .m2 repository between builds
RUN --mount=type=cache,target=/root/.m2 \
    mvn dependency:go-offline -B -pl distributed-search-write -am || true && \
    mvn dependency:resolve-plugins -B -pl distributed-search-write -am || true

# Now copy source code (changes frequently, but won't invalidate dependency cache)
COPY distributed-search-common/src ./distributed-search-common/src
COPY distributed-search-write/src ./distributed-search-write/src

# Build the application using cache mount
RUN --mount=type=cache,target=/root/.m2 \
    mvn clean package -DskipTests -pl distributed-search-write -am

# Runtime stage
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# Install curl for healthcheck
RUN apk add --no-cache curl

# Create non-root user
RUN addgroup -S spring && adduser -S spring -G spring

# Create logs directory
RUN mkdir -p /app/logs && chown -R spring:spring /app/logs

USER spring:spring

# Copy the built jar
COPY --from=builder /app/distributed-search-write/target/*.jar app.jar

# Environment variables
ENV JAVA_OPTS="-Xms256m -Xmx512m"
ENV SPRING_PROFILES_ACTIVE=dev

EXPOSE 8082

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD curl -f http://localhost:8082/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
