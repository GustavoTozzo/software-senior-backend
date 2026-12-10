# Imagem de producao do backend: compila com o Maven Wrapper e roda so o JRE.
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src src
RUN ./mvnw -B -q -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 10001 medsafe
COPY --from=build /app/target/*.jar app.jar
USER medsafe
ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
# Opcoes para o plano gratuito do Render (0,1 CPU e 512 MB): coletor serial e compilador C1 reduziram a partida de
# 152 s para 77 s e o cadastro de 7,7 s para 4,1 s no teste local com esses mesmos limites.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-jar", "/app/app.jar"]
