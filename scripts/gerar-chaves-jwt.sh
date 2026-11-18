#!/usr/bin/env bash
# Gera o par de chaves RSA usado para assinar/verificar os JWT.
# As chaves ficam em ./keys (ignorada pelo git e pelo build Docker) e nunca devem ser versionadas.
set -euo pipefail

DIR="${1:-keys}"
mkdir -p "$DIR"
chmod 700 "$DIR"

if [[ -f "$DIR/app.key" ]]; then
  echo "Chaves já existem em $DIR (apague-as para gerar novas)."
  exit 0
fi

umask 077
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$DIR/app.key" 2>/dev/null
openssl rsa -in "$DIR/app.key" -pubout -out "$DIR/app.pub" 2>/dev/null
chmod 600 "$DIR/app.key"
chmod 644 "$DIR/app.pub"
echo "Chaves geradas em $DIR/"
