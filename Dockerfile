# =====================================================================================
# SISCO / FADIDE · Escenario 5 (nube, Render): backend como WAR en Apache Tomcat 11
#   Etapa 1: Maven compila el proyecto y genera target/sisco.war (sin IDE)
#   Etapa 2: imagen oficial de Tomcat 11 con JDK 17; el WAR se publica en /sisco
# Las credenciales (DB_URL, DB_USERNAME, DB_PASSWORD, JWT_SECRET, CORS_ALLOWED_ORIGINS...)
# se definen como variables de entorno en Render, nunca en la imagen ni en el repositorio.
# =====================================================================================
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

FROM tomcat:11.0-jdk17-temurin
ENV TZ=America/Lima \
    EVIDENCIAS_DIR=/usr/local/tomcat/evidencias \
    CATALINA_OPTS="-Xms128m -Xmx320m -XX:MaxMetaspaceSize=160m -XX:+UseSerialGC -Djava.awt.headless=true -Duser.timezone=America/Lima -Dfile.encoding=UTF-8"
RUN rm -rf /usr/local/tomcat/webapps/* && mkdir -p /usr/local/tomcat/evidencias \
 && sed -i 's/<Connector port="8080" protocol="HTTP\/1.1"/<Connector port="8080" protocol="HTTP\/1.1" maxSwallowSize="20971520"/' /usr/local/tomcat/conf/server.xml
COPY --from=build /app/target/sisco.war /usr/local/tomcat/webapps/sisco.war
EXPOSE 8080
CMD ["catalina.sh", "run"]
