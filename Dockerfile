# syntax=docker/dockerfile:1

FROM maven:3.9.12-eclipse-temurin-21 AS builder
ARG MODULE
WORKDIR /build

COPY pom.xml lombok.config ./
COPY config ./config
COPY shed-planner-auth/pom.xml ./shed-planner-auth/pom.xml
COPY shed-planner-service/pom.xml ./shed-planner-service/pom.xml
COPY shed-planner-jsf/pom.xml ./shed-planner-jsf/pom.xml

COPY shed-planner-auth/src ./shed-planner-auth/src
COPY shed-planner-service/src ./shed-planner-service/src
COPY shed-planner-jsf/src ./shed-planner-jsf/src

RUN test -n "${MODULE}" \
    && mvn -pl "${MODULE}" -am package -Dmaven.test.skip=true -Dspring.cloud.contract.verifier.skip=true -Dpitest.skip=true \
    && jar_file="$(find "${MODULE}/target" -maxdepth 1 -type f -name '*.jar' ! -name 'findsecbugs-*' ! -name '*-stubs.jar' ! -name '*-sources.jar' ! -name '*-javadoc.jar' ! -name '*.original' | head -n 1)" \
    && test -n "${jar_file}" \
    && cp "${jar_file}" /build/app.jar \
    && test -f /build/app.jar

FROM eclipse-temurin:21-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl fonts-dejavu-core \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system shed \
    && useradd --system --gid shed --create-home shed \
    && mkdir -p /app/data \
    && chown -R shed:shed /app

WORKDIR /app
COPY --from=builder --chown=shed:shed /build/app.jar /app/app.jar

USER shed
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
