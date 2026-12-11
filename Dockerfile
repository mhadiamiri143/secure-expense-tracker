# Stage 1: build the JAR (this stage is not part of the final image)
FROM --platform=$BUILDPLATFORM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline
COPY src ./src
RUN mvn -B -ntp package -DskipTests

# Stage 2: run it with only a Java runtime
FROM eclipse-temurin:21-jre-noble
WORKDIR /app
RUN useradd --system --uid 10001 appuser && mkdir logs data && chown appuser logs data
COPY --from=build /build/target/expense-tracker-*.jar app.jar
USER appuser
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
