FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline

COPY src ./src
RUN mvn clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

COPY --from=build /app/target/carbon-neutral-scm-1.0.0-jar-with-dependencies.jar app.jar

COPY config ./config

RUN mkdir -p logs

CMD ["java", "-jar", "app.jar"]
