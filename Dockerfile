# One file for all Java services: docker-compose.yml passes the module name in SERVICE.

# Builds every module once; the images of all services share this result.
FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /src
COPY mvnw pom.xml ./
COPY .mvn .mvn
COPY discovery-service discovery-service
COPY config-service config-service
COPY api-gateway api-gateway
COPY user-service user-service
COPY alert-service alert-service
COPY analytics-service analytics-service
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests

# Unpacks the jar: the service then starts faster and needs less memory than from one big file.
FROM build AS unpack
ARG SERVICE
RUN java -Djarmode=tools -jar ${SERVICE}/target/${SERVICE}-*.jar extract --destination /app \
    && mv /app/${SERVICE}-*.jar /app/app.jar

FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S app && adduser -S app -G app && mkdir /data && chown app:app /data
USER app
WORKDIR /app
COPY --from=unpack /app .
ENTRYPOINT ["java", "-jar", "app.jar"]
