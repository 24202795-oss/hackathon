# Multi-stage Docker build for Render (and any Docker host).
# Serves both the frontend website and the /api/* Java backend from one server.

FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

COPY pom.xml .
RUN mvn -q -B dependency:go-offline

COPY src ./src
RUN mvn -q -B -DskipTests compile dependency:copy-dependencies -DoutputDirectory=build/dependency

FROM eclipse-temurin:17-jre
WORKDIR /app

COPY --from=build /app/build/classes ./build/classes
COPY --from=build /app/build/dependency ./build/dependency
COPY frontend ./frontend
COPY users.txt categories.txt income.txt expenses.txt budgets.txt savings.txt ./

RUN mkdir -p /app/.runtime
ENV SMARTSPEND_ROOT=/app
WORKDIR /app/.runtime

EXPOSE 8080
CMD ["java", "-cp", "/app/build/classes:/app/build/dependency/*", "hackathon.web.WebServer"]
