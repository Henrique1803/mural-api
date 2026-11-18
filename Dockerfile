# ---------- Etapa 1: build ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

# ---------- Etapa 2: execução ----------
FROM eclipse-temurin:17-jre-alpine

# UID do usuário da aplicação; ajustável para coincidir com o dono das chaves JWT montadas
ARG APP_UID=10001
RUN addgroup -S -g "${APP_UID}" mural && adduser -S -D -H -u "${APP_UID}" -G mural mural

WORKDIR /app
COPY --from=build --chown=mural:mural /build/target/mural-api.jar app.jar

USER mural
EXPOSE 8080

HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=5 \
  CMD wget -q -O /dev/null http://127.0.0.1:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
