# Multi-stage build for PolyLearn REST API

# Stage 1: Build
FROM gradle:8.11-jdk21 AS build
WORKDIR /app
COPY build.gradle settings.gradle ./
COPY src ./src
RUN gradle build --no-daemon -x test

# Stage 2: Runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Copy compiled application
COPY --from=build /app/build/libs/*.jar app.jar

# Create artifacts directory
RUN mkdir -p artifacts/models artifacts/logs artifacts/plots

# Expose API port
EXPOSE 8080

# Health check
HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider http://localhost:8080/health || exit 1

# Run API server
CMD ["java", "-cp", "app.jar", "ApiServer"]

# Alternative: Run CLI (override CMD with: docker run -it <image> java -cp app.jar Main)
# docker run -it polylearn java -cp app.jar Main
