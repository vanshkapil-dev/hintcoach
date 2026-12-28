# Stage 1: build the jar. This stage has Maven and the JDK and is thrown away afterwards.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
# Dependencies first: Docker reuses this slow layer until pom.xml changes.
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src/main src/main
# Tests run in CI, not here.
RUN mvn -q -B package -Dmaven.test.skip=true

# Stage 2: the image we ship. Only a Java runtime and our jar.
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system hintcoach
COPY --from=build /app/target/backend-*.jar app.jar
# Never run a web server as root.
USER hintcoach
EXPOSE 8080
# Sized for Render's free plan (512 MB): half for the heap, the rest for everything else Java needs.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50", "-XX:+UseSerialGC", "-jar", "app.jar"]
