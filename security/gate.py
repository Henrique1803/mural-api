#!/usr/bin/env python3
"""Security gate da mural-api.

Lê os relatórios brutos de cada ferramenta, normaliza os achados em um formato comum e escreve
um resumo (no $GITHUB_STEP_SUMMARY quando roda no GitHub Actions).

Fase atual: consolidação. O gate já é *fail-closed* para problemas operacionais (relatório
ausente, JSON inválido, job de análise que não terminou com sucesso), mas ainda não aplica a
política de bloqueio por severidade, que virá de security/policy.yml.

Uso: python3 security/gate.py --relatorios <dir> [--saida achados.json]
"""

from __future__ import annotations

import argparse
import json
import os
import sys
from collections import Counter
from dataclasses import asdict, dataclass
from pathlib import Path

SEVERIDADES = ["CRITICAL", "HIGH", "MEDIUM", "LOW", "INFO"]

# Semgrep usa ERROR/WARNING/INFO; o mapeamento abaixo coloca tudo na mesma escala.
SEVERIDADE_SEMGREP = {"ERROR": "HIGH", "WARNING": "MEDIUM", "INFO": "LOW"}


@dataclass
class Achado:
    categoria: str  # secrets | sast | sca | iac | dast
    ferramenta: str
    id: str
    severidade: str
    titulo: str
    local: str
    escopo: str = "n/a"  # runtime | dev | n/a
    correcao: str | None = None
    severidade_original: str | None = None


@dataclass
class Analise:
    """Situação de uma ferramenta: se rodou de forma válida e o que cobriu."""

    categoria: str
    ferramenta: str
    relatorio: str
    valida: bool = False
    cobertura: str = "-"
    problema: str | None = None


def carregar_json(caminho: Path):
    with caminho.open(encoding="utf-8") as arquivo:
        return json.load(arquivo)


# ----------------------------------------------------------------------------- leitores


def ler_gitleaks(dados, analise: Analise, dir_relatorios: Path) -> list[Achado]:
    if not isinstance(dados, list):
        raise ValueError("formato inesperado: esperava uma lista")
    commits = dir_relatorios / "gitleaks-commits.txt"
    if commits.exists():
        analise.cobertura = f"{commits.read_text().strip()} commits (todas as refs)"
    return [
        Achado(
            categoria="secrets",
            ferramenta="gitleaks",
            id=item.get("RuleID", "?"),
            severidade="CRITICAL",
            titulo=item.get("Description", "segredo detectado"),
            local=f"{item.get('File')}:{item.get('StartLine')} @ {str(item.get('Commit', ''))[:8]}",
        )
        for item in dados
    ]


def ler_semgrep(dados, analise: Analise, _dir: Path) -> list[Achado]:
    escaneados = dados.get("paths", {}).get("scanned", [])
    erros = dados.get("errors", [])
    analise.cobertura = f"{len(escaneados)} arquivos"
    if erros:
        analise.cobertura += f", {len(erros)} erro(s) de análise"
    achados = []
    for r in dados.get("results", []):
        original = r.get("extra", {}).get("severity", "INFO")
        achados.append(
            Achado(
                categoria="sast",
                ferramenta="semgrep",
                id=r.get("check_id", "?").split(".")[-1],
                severidade=SEVERIDADE_SEMGREP.get(original, "INFO"),
                severidade_original=original,
                titulo=r.get("extra", {}).get("message", "").strip().split("\n")[0][:160],
                local=f"{r.get('path')}:{r.get('start', {}).get('line')}",
            )
        )
    return achados


def ler_trivy_vuln(dados, analise: Analise, _dir: Path, origem: str) -> list[Achado]:
    achados = []
    pacotes = 0
    for resultado in dados.get("Results", []) or []:
        lista = resultado.get("Packages") or []
        pacotes += len(lista)
        dev = {p.get("ID") for p in lista if p.get("Dev")}
        for v in resultado.get("Vulnerabilities", []) or []:
            achados.append(
                Achado(
                    categoria="sca",
                    ferramenta=f"trivy ({origem})",
                    id=v.get("VulnerabilityID", "?"),
                    severidade=v.get("Severity", "UNKNOWN").upper(),
                    titulo=(v.get("Title") or v.get("PkgName", ""))[:160],
                    local=f"{v.get('PkgName')}@{v.get('InstalledVersion')}",
                    escopo="dev" if v.get("PkgID") in dev else "runtime",
                    correcao=v.get("FixedVersion") or None,
                )
            )
    if pacotes:
        analise.cobertura = f"{pacotes} pacotes"
    return achados


def ler_sbom(dados, analise: Analise, _dir: Path) -> list[Achado]:
    componentes = dados.get("components", [])
    analise.cobertura = f"{len(componentes)} componentes (CycloneDX {dados.get('specVersion')})"
    return []


def ler_trivy_iac(dados, analise: Analise, _dir: Path) -> list[Achado]:
    achados = []
    alvos = []
    for resultado in dados.get("Results", []) or []:
        resumo = resultado.get("MisconfSummary", {}) or {}
        alvos.append(f"{resultado.get('Target')} ({resumo.get('Successes', 0)} ok, {resumo.get('Failures', 0)} falhas)")
        for m in resultado.get("Misconfigurations", []) or []:
            if m.get("Status") != "FAIL":
                continue
            achados.append(
                Achado(
                    categoria="iac",
                    ferramenta="trivy config",
                    id=m.get("ID", "?"),
                    severidade=m.get("Severity", "UNKNOWN").upper(),
                    titulo=m.get("Title", "")[:160],
                    local=f"{resultado.get('Target')}:{(m.get('CauseMetadata') or {}).get('StartLine', '?')}",
                )
            )
    analise.cobertura = "; ".join(alvos) if alvos else "nenhum arquivo de IaC reconhecido"
    if not alvos:
        analise.problema = "nenhum arquivo de IaC foi analisado"
    return achados


# relatório esperado -> (categoria, ferramenta, leitor)
ESPERADOS = {
    "gitleaks.json": ("secrets", "gitleaks", ler_gitleaks),
    "semgrep.json": ("sast", "semgrep", ler_semgrep),
    "sbom-backend.json": ("sca", "cyclonedx (SBOM backend)", ler_sbom),
    "trivy-sca-backend.json": ("sca", "trivy (backend)", lambda d, a, p: ler_trivy_vuln(d, a, p, "backend")),
    "trivy-sca-frontend.json": ("sca", "trivy (frontend)", lambda d, a, p: ler_trivy_vuln(d, a, p, "frontend")),
    "trivy-iac.json": ("iac", "trivy config", ler_trivy_iac),
}

JOB_DA_CATEGORIA = {"secrets": "secrets", "sast": "sast", "sca": "sca", "iac": "iac"}


# ----------------------------------------------------------------------------- execução


def avaliar(dir_relatorios: Path, resultado_jobs: dict) -> tuple[list[Analise], list[Achado]]:
    analises: list[Analise] = []
    achados: list[Achado] = []
    for nome, (categoria, ferramenta, leitor) in ESPERADOS.items():
        analise = Analise(categoria=categoria, ferramenta=ferramenta, relatorio=nome)
        analises.append(analise)
        caminho = dir_relatorios / nome
        if not caminho.exists():
            analise.problema = "relatório ausente"
            continue
        try:
            achados.extend(leitor(carregar_json(caminho), analise, dir_relatorios))
        except (json.JSONDecodeError, ValueError, AttributeError, TypeError) as erro:
            analise.problema = f"relatório inválido ({erro.__class__.__name__}: {erro})"
            continue
        job = resultado_jobs.get(JOB_DA_CATEGORIA[categoria], {}).get("result")
        if job and job != "success":
            analise.problema = f"job '{JOB_DA_CATEGORIA[categoria]}' terminou como '{job}'"
            continue
        analise.valida = analise.problema is None
    return analises, achados


def tabela_severidades(achados: list[Achado]) -> list[str]:
    linhas = ["| Categoria | " + " | ".join(SEVERIDADES) + " | Total |", "|---" * (len(SEVERIDADES) + 2) + "|"]
    for categoria in ["secrets", "sast", "sca", "iac"]:
        contagem = Counter(a.severidade for a in achados if a.categoria == categoria)
        total = sum(contagem.values())
        linhas.append(
            f"| {categoria} | " + " | ".join(str(contagem.get(s, 0)) for s in SEVERIDADES) + f" | {total} |"
        )
    return linhas


def resumo_markdown(analises: list[Analise], achados: list[Achado], resultado_jobs: dict) -> str:
    falhas = [a for a in analises if not a.valida]
    linhas = ["# Security gate", ""]
    if falhas:
        linhas += ["**Resultado: FALHA OPERACIONAL** — ao menos uma análise não produziu resultado válido.", ""]
    else:
        linhas += ["**Resultado: análises válidas.** A política de bloqueio por severidade ainda não está ativa.", ""]

    if resultado_jobs:
        linhas += ["## Jobs", "", "| Job | Resultado |", "|---|---|"]
        linhas += [f"| {job} | {info.get('result')} |" for job, info in resultado_jobs.items()]
        linhas.append("")

    linhas += ["## Cobertura", "", "| Categoria | Ferramenta | Relatório | Situação | Cobertura |", "|---|---|---|---|---|"]
    for a in analises:
        situacao = "válida" if a.valida else f"**{a.problema}**"
        linhas.append(f"| {a.categoria} | {a.ferramenta} | `{a.relatorio}` | {situacao} | {a.cobertura} |")

    linhas += ["", "## Achados por severidade", ""] + tabela_severidades(achados)

    sca_runtime = [a for a in achados if a.categoria == "sca" and a.escopo == "runtime"]
    sca_dev = [a for a in achados if a.categoria == "sca" and a.escopo == "dev"]
    linhas += [
        "",
        f"SCA: {len(sca_runtime)} em dependências de runtime, {len(sca_dev)} em dependências de desenvolvimento; "
        f"{sum(1 for a in achados if a.categoria == 'sca' and not a.correcao)} sem versão corrigida.",
    ]

    relevantes = [a for a in achados if a.severidade in ("CRITICAL", "HIGH")]
    if relevantes:
        linhas += [
            "",
            "<details><summary>Achados CRITICAL e HIGH</summary>",
            "",
            "| Severidade | Categoria | ID | Local | Escopo | Correção |",
            "|---|---|---|---|---|---|",
        ]
        ordem = {s: i for i, s in enumerate(SEVERIDADES)}
        for a in sorted(relevantes, key=lambda x: (ordem.get(x.severidade, 9), x.categoria, x.local)):
            linhas.append(f"| {a.severidade} | {a.categoria} | {a.id} | `{a.local}` | {a.escopo} | {a.correcao or '—'} |")
        linhas += ["", "</details>"]
    return "\n".join(linhas) + "\n"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("--relatorios", type=Path, required=True)
    parser.add_argument("--saida", type=Path)
    args = parser.parse_args()

    resultado_jobs = json.loads(os.environ.get("RESULTADO_JOBS") or "{}")
    analises, achados = avaliar(args.relatorios, resultado_jobs)
    resumo = resumo_markdown(analises, achados, resultado_jobs)

    destino = os.environ.get("GITHUB_STEP_SUMMARY")
    if destino:
        with open(destino, "a", encoding="utf-8") as arquivo:
            arquivo.write(resumo)
    print(resumo)

    if args.saida:
        args.saida.parent.mkdir(parents=True, exist_ok=True)
        args.saida.write_text(
            json.dumps(
                {"analises": [asdict(a) for a in analises], "achados": [asdict(a) for a in achados]},
                ensure_ascii=False,
                indent=2,
            ),
            encoding="utf-8",
        )

    # Fail-closed: análise que não produziu resultado válido nunca conta como "zero achados".
    if any(not a.valida for a in analises):
        print("FALHA OPERACIONAL: ver tabela de cobertura.", file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
