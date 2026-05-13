# Etap 1: budowanie WAR przez Maven
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
# Pobierz zależności osobno — warstwa cache przy kolejnych buildach
RUN mvn dependency:go-offline -q
COPY src ./src
RUN mvn package -DskipTests -q

# Etap 2: Tomcat 10 + nasz WAR
FROM tomcat:10.1-jdk17
# Usuń domyślne aplikacje Tomcata
RUN rm -rf /usr/local/tomcat/webapps/*
# Skopiuj zbudowany WAR jako ROOT (dostępny pod /)
COPY --from=build /app/target/jms-demo.war /usr/local/tomcat/webapps/ROOT.war
EXPOSE 8080