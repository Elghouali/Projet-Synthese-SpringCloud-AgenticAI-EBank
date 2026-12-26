FROM maven:3.9.9-eclipse-temurin-21 AS builder
WORKDIR /src
COPY pom.xml ./
COPY discovery-service ./discovery-service
COPY config-service ./config-service
COPY customer-service ./customer-service
COPY ebank-service ./ebank-service
COPY credit-service ./credit-service
COPY notification-service ./notification-service
COPY audit-service ./audit-service
COPY gateway-service ./gateway-service
COPY chatbot-service ./chatbot-service
COPY infra/docker/HealthProbe.java ./HealthProbe.java
RUN javac -d /tmp/health-probe HealthProbe.java
RUN mvn -B -DskipTests package
FROM eclipse-temurin:21-jre
# Apply available distribution security updates before dropping privileges.
# Retry transient mirror sync failures; never continue with failed or stale indexes.
RUN set -eu; \
    for attempt in 1 2 3 4; do \
      rm -rf /var/lib/apt/lists/*; \
      if apt-get -o Acquire::Retries=3 -o APT::Update::Error-Mode=any update \
        && DEBIAN_FRONTEND=noninteractive apt-get -o Acquire::Retries=3 upgrade -y; then \
        rm -rf /var/lib/apt/lists/*; exit 0; \
      fi; \
      if [ "$attempt" -eq 4 ]; then exit 1; fi; \
      sleep "$((attempt * 15))"; \
    done
# The base image ships an unused service manager with known vulnerabilities.
RUN rm -f /usr/bin/pebble
ARG MODULE
WORKDIR /app
COPY --from=builder /tmp/health-probe/HealthProbe.class /app/HealthProbe.class
COPY --from=builder /src/${MODULE}/target/${MODULE}-1.0.0.jar app.jar
USER 10001:10001
ENTRYPOINT ["java","-jar","/app/app.jar"]
