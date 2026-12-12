# Backend image (D42): Maven build on a JDK, then only the jar on a JRE, run by a user without root.
# Tests are not run here (they need Docker for Testcontainers); CI runs them.

FROM eclipse-temurin:21-jdk-noble AS build
WORKDIR /src
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw
# Dependencies in their own layer: rebuilt only when pom.xml changes.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q -DskipTests package \
    && cp target/groupbuy-backend-*.jar /src/app.jar

FROM eclipse-temurin:21-jre-noble
# curl for the health check in docker-compose.yml.
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*
RUN groupadd --system app \
    && useradd --system --gid app --no-create-home --shell /usr/sbin/nologin app \
    && mkdir -p /data/images \
    && chown app:app /data/images
# Photos (D39) go to a volume mounted at /data/images; a new named volume takes over the owner of
# this directory, so the app user can write to it.
ENV IMAGES_DIR=/data/images
WORKDIR /app
COPY --from=build /src/app.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
