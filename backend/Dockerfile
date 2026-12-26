FROM maven:3-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
COPY src src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:25-jre
RUN useradd --system app
COPY --from=build /app/target/*.jar /app.jar
USER app
ENTRYPOINT ["java", "-jar", "/app.jar"]
