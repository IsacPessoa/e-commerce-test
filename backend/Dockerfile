# syntax=docker/dockerfile:1

# ---- build ---------------------------------------------------------------
FROM eclipse-temurin:25-jdk AS build
WORKDIR /build

# Dependencies first: this layer is rebuilt only when the pom changes.
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline

# Tests run in CI (./mvnw verify); the image build only packages.
COPY src src
RUN ./mvnw -B -q -DskipTests package && cp target/backend-*-SNAPSHOT.jar app.jar

# ---- run -----------------------------------------------------------------
FROM eclipse-temurin:25-jre
WORKDIR /app

RUN useradd --system --uid 10001 --create-home app \
    && mkdir -p /data/uploads && chown -R app /data
USER app

COPY --from=build /build/app.jar app.jar

ENV APP_STORAGE_LOCAL_DIR=/data/uploads \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
VOLUME /data/uploads
EXPOSE 8080

# Port 8080 inside the container; compose publishes only the frontend, which proxies /api here.
ENTRYPOINT ["java", "-jar", "app.jar"]
