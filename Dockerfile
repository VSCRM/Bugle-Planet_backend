# syntax=docker/dockerfile:1

# ---- Build: compile and package the jar (tests need Docker, so they run in CI/locally, not here) ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /build
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw
# Only a cache warm-up: dependencies are downloaded in their own layer, so a code change does not repeat it
RUN ./mvnw -B -ntp dependency:go-offline || true
COPY src src
RUN ./mvnw -B -ntp -DskipTests package

# ---- Run: a JRE and the jar, nothing else, as a user without rights ----
FROM eclipse-temurin:25-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
COPY --from=build /build/target/backend-*.jar app.jar
USER app

# The compose.yaml of local development does not exist here; the database comes from SPRING_DATASOURCE_*
ENV SPRING_DOCKER_COMPOSE_ENABLED=false
# Small hosts (Render free: 512 MB): leave room for the JVM itself; tune with JAVA_OPTS without rebuilding
ENV JAVA_OPTS="-XX:MaxRAMPercentage=65 -XX:+UseSerialGC -Duser.timezone=UTC"

# The port itself comes from PORT (Render sets it); 8080 otherwise
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
