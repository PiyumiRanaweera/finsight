# The whole app in one container, for hosts that run a single service (see render.yaml).
# With compose.yml, the frontend and backend run separately instead.
FROM node:22-alpine AS frontend
WORKDIR /app
COPY finsight-frontend/package.json finsight-frontend/package-lock.json ./
RUN npm ci
COPY finsight-frontend/ .
RUN npm run build

FROM maven:3.9-eclipse-temurin-21-alpine AS backend
WORKDIR /app
COPY finsight-backend/pom.xml .
COPY finsight-backend/src src
# Spring Boot serves whatever is in here
COPY --from=frontend /app/dist src/main/resources/static
RUN --mount=type=cache,target=/root/.m2 \
    mvn --batch-mode --no-transfer-progress package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN adduser -S finsight && chown finsight /app
USER finsight
COPY --from=backend /app/target/finsight-backend-*.jar /tmp/app.jar
RUN java -Djarmode=tools -jar /tmp/app.jar extract --destination . --force
# Sized for 512 MB of memory, and for starting quickly on a slow processor
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=45 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k"
# Starts the app once, without a database, and saves the loaded classes: about half the start-up time.
RUN JWT_SECRET=only-used-while-building-this-image-0000 DB_PASSWORD= \
    java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh \
      -Dspring.flyway.enabled=false -Dspring.jpa.hibernate.ddl-auto=none \
      -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
      -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect \
      -jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:SharedArchiveFile=app.jsa", "-jar", "app.jar"]
