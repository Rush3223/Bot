# Stage 1: Build the application
FROM maven:3.8.4-openjdk-11 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline
COPY src ./src
RUN mvn clean package

# Stage 2: Create the final runtime image
FROM eclipse-temurin:11-jre-focal
WORKDIR /app
# Copy the executable JAR from the build stage
COPY --from=build /app/target/telegram-gpt-bot-1.0-SNAPSHOT-jar-with-dependencies.jar ./app.jar
# Set the command to run the bot
CMD ["java", "-jar", "app.jar"]
