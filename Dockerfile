FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
COPY pom.xml .
COPY src/main src/main
RUN mvn -B -ntp -Dmaven.test.skip=true package

FROM eclipse-temurin:25-jre
WORKDIR /app
RUN mkdir -p uploads/listings && chown -R 10001:10001 uploads
COPY --from=build /build/target/*.jar app.jar
USER 10001:10001
ENV SPRING_PROFILES_ACTIVE=prod PORT=8080
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java -jar app.jar --server.port=$PORT"]
