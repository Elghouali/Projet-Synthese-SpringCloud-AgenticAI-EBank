FROM maven:3.9.9-eclipse-temurin-21 AS builder
WORKDIR /src
COPY pom.xml ./
COPY discovery-service ./discovery-service
COPY config-service ./config-service
COPY customer-service ./customer-service
COPY ebank-service ./ebank-service
COPY gateway-service ./gateway-service
COPY chatbot-service ./chatbot-service
COPY infra/docker/HealthProbe.java ./HealthProbe.java
RUN javac -d /tmp/health-probe HealthProbe.java
ARG MODULE
RUN mvn -B -pl ${MODULE} -am -DskipTests package
FROM eclipse-temurin:21-jre
# Apply available distribution security updates before dropping privileges.
RUN apt-get update && apt-get upgrade -y && rm -rf /var/lib/apt/lists/*
ARG MODULE
WORKDIR /app
COPY --from=builder /tmp/health-probe/HealthProbe.class /app/HealthProbe.class
COPY --from=builder /src/${MODULE}/target/${MODULE}-1.0.0.jar app.jar
USER 10001:10001
ENTRYPOINT ["java","-jar","/app/app.jar"]
