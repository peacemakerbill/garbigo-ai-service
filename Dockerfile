# Garbigo AI service. Multi-stage build, runs as a non-root user.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY pom.xml .
COPY .mvn/ .mvn/
COPY mvnw mvnw
RUN chmod +x mvnw
RUN ./mvnw dependency:go-offline -B
COPY src ./src
RUN ./mvnw clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd -r -s /bin/false springuser
COPY --from=build /app/target/*.jar app.jar
RUN chown springuser:springuser app.jar
USER springuser
EXPOSE 8085
ENTRYPOINT ["java", "-jar", "app.jar"]
