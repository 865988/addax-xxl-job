FROM eclipse-temurin:21-jdk AS builder
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN apt-get update && apt-get install -y maven && rm -rf /var/lib/apt/lists/* \
    && mvn clean package -DskipTests -B

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=builder /build/target/addax-xxl-job-executor-*.jar app.jar
ENV SPRING_PROFILES_ACTIVE=prod \
    LOG_RETENTION_DAYS=40 \
    ADDAX_HOME=/opt/addax
EXPOSE 8080 9999
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
