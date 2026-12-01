# syntax=docker/dockerfile:1
# Builds either Spring Boot service: docker build -f docker/Dockerfile --build-arg MODULE=api .
ARG MODULE=api

FROM eclipse-temurin:21.0.13_9-jdk-noble AS build
ARG MODULE
WORKDIR /src
# Build scripts first so dependency resolution is cached until they change.
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
COPY build-logic build-logic
COPY common/build.gradle.kts common/
COPY api/build.gradle.kts api/
COPY worker/build.gradle.kts worker/
COPY load-tests/build.gradle.kts load-tests/
COPY chaos-bench/build.gradle.kts chaos-bench/
RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon -q :${MODULE}:dependencies > /dev/null
COPY common common
COPY ${MODULE} ${MODULE}
RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon -q :${MODULE}:bootJar \
 && java -Djarmode=tools -jar ${MODULE}/build/libs/app.jar extract --layers --destination /extracted

FROM eclipse-temurin:21.0.13_9-jre-noble
RUN useradd --system --uid 10001 --no-create-home --shell /usr/sbin/nologin app
WORKDIR /app
# Least-frequently-changing layers first, so a code change only replaces the last layer.
COPY --from=build /extracted/dependencies/ ./
COPY --from=build /extracted/spring-boot-loader/ ./
COPY --from=build /extracted/snapshot-dependencies/ ./
COPY --from=build /extracted/application/ ./
USER 10001
# Size the heap from the container's memory limit, not the host's; die (and get restarted)
# on OOM instead of limping along.
ENV JDK_JAVA_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
