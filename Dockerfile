FROM eclipse-temurin:21-jdk AS construccion
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY src src
RUN ./mvnw -B -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system sigpan
COPY --from=construccion /app/target/*.jar app.jar
USER sigpan
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
