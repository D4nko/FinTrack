# syntax=docker/dockerfile:1
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml ./
COPY src/main ./src/main
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -Dmaven.test.skip=true package \
    && cp target/FinTrack-*.jar /workspace/fintrack.jar

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S fintrack && adduser -S -G fintrack fintrack
COPY --from=build --chown=fintrack:fintrack /workspace/fintrack.jar /app/fintrack.jar
USER fintrack
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/fintrack.jar"]
