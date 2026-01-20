# Multi-stage build for Write Service
FROM maven:3.9.5-eclipse-temurin-17-alpine AS builder

WORKDIR /app

# Copy parent pom and all module poms
COPY pom.xml .
COPY distributed-search-common/pom.xml ./distributed-search-common/
COPY distributed-search-read/pom.xml ./distributed-search-read/
COPY distributed-search-write/pom.xml ./distributed-search-write/

# Download dependencies
RUN mvn dependency:go-offline -B -pl distributed-search-write -am

# Copy source code
COPY distributed-search-common/src ./distributed-search-common/src
COPY distributed-search-write/src ./distributed-search-write/src

# Build the application
RUN mvn clean package -DskipTests -pl distributed-search-write -am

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
