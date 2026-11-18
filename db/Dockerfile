# PostgreSQL da aplicação, derivado da imagem oficial (fixada por digest).
FROM postgres:15-alpine@sha256:23799e521dee9265a8b388ecf3bc0f1eaa34b95be67f5a76af4f8f6adb44c720

# O entrypoint oficial só usa o gosu para trocar de root para "postgres" quando o container inicia
# como root. Iniciando direto como "postgres", o gosu nunca é executado. Removê-lo elimina da imagem
# um binário Go compilado com uma stdlib desatualizada (alvo de dezenas de CVEs nos scanners).
RUN apk upgrade --no-cache && rm -f /usr/local/bin/gosu

USER postgres

HEALTHCHECK --interval=5s --timeout=3s --retries=10 \
  CMD pg_isready -U "$POSTGRES_USER" -d "$POSTGRES_DB" || exit 1
