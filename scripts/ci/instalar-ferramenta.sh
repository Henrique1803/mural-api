#!/usr/bin/env bash
# Instala uma ferramenta de segurança em versão fixa, conferindo o SHA-256 do pacote
# antes de extrair. Versões e hashes ficam só aqui (fonte única para o pipeline).
#
# Política de versões: só são adotadas releases publicadas há pelo menos ~2 semanas,
# para reduzir o risco de usar uma versão comprometida logo após a publicação.
#
# Uso: scripts/ci/instalar-ferramenta.sh <gitleaks|trivy> [diretório-destino]
set -euo pipefail

ferramenta="${1:?informe gitleaks ou trivy}"
destino="${2:-$HOME/.local/bin}"
mkdir -p "$destino"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT

case "$ferramenta" in
  gitleaks)
    versao="8.30.1"
    pacote="gitleaks_${versao}_linux_x64.tar.gz"
    url="https://github.com/gitleaks/gitleaks/releases/download/v${versao}/${pacote}"
    sha256="551f6fc83ea457d62a0d98237cbad105af8d557003051f41f3e7ca7b3f2470eb"
    ;;
  trivy)
    versao="0.76.1"
    pacote="trivy_${versao}_Linux-64bit.tar.gz"
    url="https://github.com/aquasecurity/trivy/releases/download/v${versao}/${pacote}"
    sha256="c7cbe3137fb8a48a17574bede3dd6beb16742d1e9772929940fc90082c39d9c0"
    ;;
  *)
    echo "ferramenta desconhecida: $ferramenta" >&2
    exit 2
    ;;
esac

curl -sSfL --retry 3 -o "$tmp/$pacote" "$url"
echo "${sha256}  $tmp/$pacote" | sha256sum -c --quiet -
tar -xzf "$tmp/$pacote" -C "$tmp" "$ferramenta"
install -m 0755 "$tmp/$ferramenta" "$destino/$ferramenta"
echo "$ferramenta $versao instalado em $destino (sha256 conferido)"
