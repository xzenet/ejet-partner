FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /build
COPY db /build/db
COPY server/pom.xml /build/server/pom.xml
COPY server/src /build/server/src
RUN cd /build/server && mvn -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S ejet && adduser -S ejet -G ejet
COPY --from=builder /build/server/target/ejet-partner-server-*.jar /app/app.jar
RUN mkdir -p /var/lib/ejet-partner/uploads && chown -R ejet:ejet /app /var/lib/ejet-partner
USER ejet
EXPOSE 8080
ENTRYPOINT ["java", "-Duser.timezone=UTC", "-jar", "/app/app.jar"]
