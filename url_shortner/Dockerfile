# Stage 1: Build the JAR
FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app
COPY demo/demo/.mvn/ .mvn
COPY demo/demo/mvnw demo/demo/pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline
COPY demo/demo/src ./src
RUN ./mvnw clean package -DskipTests

# Stage 2: Run the JAR
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

# # Stage 1: Build the JAR
# FROM eclipse-temurin:17-jdk-alpine AS build
# WORKDIR /app
# COPY .mvn/ .mvn
# COPY mvnw pom.xml ./
# RUN ./mvnw dependency:go-offline
# COPY src ./src
# RUN ./mvnw clean package -DskipTests

# # Stage 2: Run the JAR
# FROM eclipse-temurin:17-jre-alpine
# WORKDIR /app
# COPY --from=build /app/target/*.jar app.jar
# EXPOSE 8080
# ENTRYPOINT ["java", "-jar", "app.jar"]