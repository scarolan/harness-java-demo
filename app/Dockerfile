# Build stage
FROM eclipse-temurin:21-jdk AS build
RUN apt-get update && apt-get install -y maven && rm -rf /var/lib/apt/lists/*
WORKDIR /app

RUN mkdir -p /root/.m2 && \
    printf '<settings>\n  <mirrors>\n    <mirror>\n      <id>google-maven-central</id>\n      <name>Google Maven Central Mirror</name>\n      <url>https://maven-central.storage.googleapis.com/maven2/</url>\n      <mirrorOf>central</mirrorOf>\n    </mirror>\n  </mirrors>\n</settings>\n' > /root/.m2/settings.xml

COPY pom* .
RUN if [ -f pom.xml.bak ]; then mv pom.xml.bak pom.xml; fi
RUN mvn dependency:go-offline -B -s /root/.m2/settings.xml

COPY src ./src
RUN mvn package -DskipTests -s /root/.m2/settings.xml

# Runtime stage
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

ENV PORT=8080
EXPOSE 8080

COPY --from=build /app/target/app.jar app.jar

ENTRYPOINT ["java", "-jar", "app.jar"]
