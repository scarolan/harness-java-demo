FROM eclipse-temurin:25-jre-alpine
WORKDIR /app

ENV PORT=8080
EXPOSE 8080

COPY target/app.jar app.jar

ENTRYPOINT ["java", "-jar", "app.jar"]
