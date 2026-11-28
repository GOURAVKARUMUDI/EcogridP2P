# Multi-stage build — run from the repository ROOT as build context:
#   docker build -f settlement-service/Dockerfile -t ecogrid/settlement-service .
# (docker-compose.yml does this automatically)

FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml .
COPY config-server/pom.xml config-server/pom.xml
COPY eureka-server/pom.xml eureka-server/pom.xml
COPY api-gateway/pom.xml api-gateway/pom.xml
COPY prosumer-service/pom.xml prosumer-service/pom.xml
COPY telemetry-service/pom.xml telemetry-service/pom.xml
COPY matching-service/pom.xml matching-service/pom.xml
COPY settlement-service/pom.xml settlement-service/pom.xml
COPY coverage-report/pom.xml coverage-report/pom.xml
RUN mvn -q -N install
COPY matching-service/src matching-service/src
COPY settlement-service/src settlement-service/src
RUN --mount=type=cache,target=/root/.m2 mvn -q -N install && mvn -q -pl settlement-service -am -DskipTests clean package

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
RUN useradd --system --create-home appuser
COPY --from=build /workspace/settlement-service/target/*.jar app.jar
USER appuser
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "app.jar"]
