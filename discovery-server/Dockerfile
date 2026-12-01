FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -q dependency:go-offline || true
COPY src src
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B package -DskipTests \
    && test -f target/discovery-server.jar

FROM eclipse-temurin:17-jre-alpine
RUN addgroup -S campus && adduser -S campus -G campus
WORKDIR /app
COPY --from=build /workspace/target/discovery-server.jar app.jar
USER campus
EXPOSE 8761
HEALTHCHECK --interval=15s --timeout=5s --start-period=45s --retries=5 \
  CMD wget -qO- http://127.0.0.1:8761/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
