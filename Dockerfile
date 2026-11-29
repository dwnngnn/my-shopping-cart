FROM maven:3.9-eclipse-temurin-11 AS build
ENV LANG=C.UTF-8 \
    LC_ALL=C.UTF-8
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q clean package -DskipTests

FROM tomcat:9.0-jdk11-temurin
ENV LANG=C.UTF-8 \
    LC_ALL=C.UTF-8 \
    JDK_JAVA_OPTIONS="-Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8"
RUN rm -rf /usr/local/tomcat/webapps/*
COPY --from=build /app/target/*.war /usr/local/tomcat/webapps/ROOT.war
EXPOSE 8080
CMD ["catalina.sh", "run"]