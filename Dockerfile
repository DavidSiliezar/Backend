# Usado por Render. Heroku no lo usa (sigue con el Procfile).
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/Cocesna-0.0.1-SNAPSHOT.jar app.jar
# Ajustado para una instancia de 512 MB
# TieredStopAtLevel=1: arranca mas rapido y gasta menos CPU compilando (la instancia gratis tiene 0.1 CPU)
ENV JAVA_OPTS="-Xms128m -Xmx256m -XX:MaxMetaspaceSize=128m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java -Dserver.port=${PORT:-8080} $JAVA_OPTS -jar app.jar"]
