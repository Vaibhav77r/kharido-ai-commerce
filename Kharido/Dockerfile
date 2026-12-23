FROM node:24-alpine AS ui
WORKDIR /web
COPY web/ .
RUN npm ci && npx vite build

FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /app
COPY pom.xml .
COPY src src
COPY --from=ui /web/dist/ src/main/resources/static/
RUN mvn -B -DskipTests clean package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=builder /app/target/kharido-1.0.jar app.jar
USER 10001
EXPOSE 8080
ENTRYPOINT ["java","-XX:MaxRAMPercentage=70.0","-XX:+UseSerialGC","-jar","app.jar"]
