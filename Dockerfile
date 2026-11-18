# Imagens base fixadas por digest: o build não muda se a tag for republicada. Para atualizar,
# troque tag e digest juntos (docker pull <tag> && docker inspect --format '{{index .RepoDigests 0}}' <tag>).

# ---------- Etapa 1: build ----------
FROM maven:3.9-eclipse-temurin-17@sha256:1a352420f7aba21f5ad08df31bab55f74c013fb491f1ae8ab1dd7ff9ed698584 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

# ---------- Etapa 2: execução ----------
FROM eclipse-temurin:17-jre-alpine@sha256:e2ba4e947bd5e236a9866fbdda03e4936036cb9e9d16ea0d84d103d6634a5c21

# Aplica correções de pacotes do Alpine publicadas depois da imagem base
RUN apk upgrade --no-cache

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
