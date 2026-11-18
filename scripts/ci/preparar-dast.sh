#!/usr/bin/env bash
# Prepara a aplicação já em execução para o DAST:
#   - salva a especificação OpenAPI em <dir>/openapi.json;
#   - cria um usuário comum e recados, para que existam objetos a serem testados;
#   - obtém um token do administrador (cobre também os endpoints restritos a ADMIN).
# Imprime apenas o token na saída padrão. As credenciais vêm do .env gerado no próprio job.
#
# Uso: TOKEN=$(scripts/ci/preparar-dast.sh relatorios)
set -euo pipefail
cd "$(dirname "$0")/../.."

saida="${1:?informe o diretório de relatórios}"
base="${BASE_URL:-http://127.0.0.1:8080}"
mkdir -p "$saida"

set -a
# shellcheck disable=SC1091
. ./.env
set +a

json() { curl -sS --fail-with-body -H 'Content-Type: application/json' "$@"; }
campo() { python3 -c "import json,sys; print(json.load(sys.stdin)['$1'])"; }

curl -sS --fail "$base/v3/api-docs" -o "$saida/openapi.json"

senha="$(openssl rand -hex 16)"
json -X POST "$base/usuarios" -d "{\"username\":\"dast-usuario\",\"senha\":\"$senha\"}" > /dev/null
token_usuario="$(json -X POST "$base/login" -d "{\"username\":\"dast-usuario\",\"senha\":\"$senha\"}" | campo accessToken)"
# O ZAP preenche parâmetros numéricos de caminho com o valor 10 (/recados/10). Em um banco novo os ids
# começam em 1, então 12 recados garantem que GET/DELETE /recados/{id} atinjam um objeto que existe.
for i in $(seq 1 12); do
  json -X POST "$base/recados" -H "Authorization: Bearer $token_usuario" \
    -d "{\"conteudo\":\"Recado $i criado para o DAST\"}" > /dev/null
done

json -X POST "$base/login" -d "{\"username\":\"$ADMIN_USERNAME\",\"senha\":\"$ADMIN_PASSWORD\"}" | campo accessToken
