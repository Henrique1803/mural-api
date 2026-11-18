#!/usr/bin/env bash
# Prepara o ambiente local: chaves JWT e arquivo .env com senhas aleatórias.
set -euo pipefail
cd "$(dirname "$0")/.."

./scripts/gerar-chaves-jwt.sh keys

if [[ -f .env ]]; then
  echo ".env já existe; mantido sem alterações."
  exit 0
fi

aleatorio() { openssl rand -base64 24 | tr -dc 'A-Za-z0-9' | head -c 24; }

umask 077
sed -e "s|^POSTGRES_PASSWORD=.*|POSTGRES_PASSWORD=$(aleatorio)|" \
    -e "s|^ADMIN_PASSWORD=.*|ADMIN_PASSWORD=$(aleatorio)|" \
    -e "s|^APP_UID=.*|APP_UID=$(id -u)|" \
    .env.example > .env
echo ".env criado com senhas aleatórias (não versionar)."
