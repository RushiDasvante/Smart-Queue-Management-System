# ── Stage 1: Build ────────────────────────────────────────────────────────────
# Use the full JDK to compile and package the application
FROM maven:3.9.6-eclipse-temurin-17 AS builder

WORKDIR /app

# Copy the POM first and resolve dependencies in a separate layer.
# This layer is cached as long as pom.xml doesn't change,
# so subsequent builds that only touch source files skip this step.
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy source and build the fat JAR
COPY src ./src
RUN mvn clean package -DskipTests -B

# ── Stage 2: Run ──────────────────────────────────────────────────────────────
# Use a minimal JRE image — no compiler, no Maven, ~200MB smaller
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# Non-root user for security — never run as root in production
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

# Copy only the fat JAR from the builder stage
COPY --from=builder /app/target/smart-queue-management-1.0.0.jar app.jar

# Give ownership to the non-root user
RUN chown appuser:appgroup app.jar

USER appuser

# Document the port (does not publish it — docker-compose handles that)
EXPOSE 8080

# JVM tuning for containers:
#   -XX:+UseContainerSupport        honours Docker memory limits
#   -XX:MaxRAMPercentage=75.0       use up to 75% of the container's RAM
#   -Djava.security.egd=...         faster startup (avoids /dev/random blocking)
ENTRYPOINT ["java", \
            "-XX:+UseContainerSupport", \
            "-XX:MaxRAMPercentage=75.0", \
            "-Djava.security.egd=file:/dev/./urandom", \
            "-jar", "app.jar"]