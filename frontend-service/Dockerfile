FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN mvn -B clean verify
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
RUN mkdir /data
COPY --from=build /build/target/*.jar /app/service.jar
ENTRYPOINT ["java","-jar","/app/service.jar"]
