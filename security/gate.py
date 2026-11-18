#!/usr/bin/env python3
"""Security gate da mural-api.

Lê os relatórios brutos de cada ferramenta, normaliza os achados em um formato comum e aplica a
política de security/policy.toml com as exceções de security/exceptions.toml.

Resultado (código de saída):
  0  APROVADO           nenhum achado bloqueante sem exceção válida
  1  BLOQUEADO          há achado que a política manda bloquear
  2  FALHA OPERACIONAL  alguma análise não produziu resultado válido, cobertura abaixo do mínimo
                        ou configuração de política/exceções inválida (fail-closed)

Uso: python3 security/gate.py --relatorios <dir> [--saida achados.json] [--hoje AAAA-MM-DD]
"""

from __future__ import annotations

import argparse
import json
import os
import sys
import tomllib
from collections import Counter
from dataclasses import asdict, dataclass, field
from datetime import date
from pathlib import Path

SEVERIDADES = ["CRITICAL", "HIGH", "MEDIUM", "LOW", "INFO"]
CATEGORIAS = ["secrets", "sast", "sca", "iac"]
CLASSIFICACOES = {"falso-positivo", "nao-aplicavel", "risco-aceito"}
CAMPOS_EXCECAO = [
    "id", "categoria", "local", "classificacao", "justificativa", "risco_residual",
    "controles", "criada_em", "expira_em", "revisar_quando",
]

# Semgrep usa ERROR/WARNING/INFO; o mapeamento abaixo coloca tudo na mesma escala.
SEVERIDADE_SEMGREP = {"ERROR": "HIGH", "WARNING": "MEDIUM", "INFO": "LOW"}

DIRETORIO_PADRAO = Path(__file__).resolve().parent


@dataclass
class Achado:
    categoria: str  # secrets | sast | sca | iac
    ferramenta: str
    id: str
    severidade: str
    titulo: str
    local: str
    escopo: str = "n/a"  # runtime | dev | n/a
    correcao: str | None = None
    severidade_original: str | None = None
    decisao: str = "aviso"  # bloqueia | excecao | aviso
    excecao: str | None = None  # observação sobre a exceção aplicada ou vencida


@dataclass
class Analise:
    """Situação de uma ferramenta: se rodou de forma válida e o que cobriu."""

    categoria: str
    ferramenta: str
    relatorio: str
    valida: bool = False
    cobertura: str = "-"
    quantidade: int | None = None
    minimo: int | None = None
    problema: str | None = None


@dataclass
class Excecao:
    dados: dict
    vencida: bool = False
    usada: bool = False
    erros: list[str] = field(default_factory=list)

    @property
    def rotulo(self) -> str:
        return f"{self.dados.get('id')} ({self.dados.get('local')})"


def carregar_json(caminho: Path):
    with caminho.open(encoding="utf-8") as arquivo:
        return json.load(arquivo)


# ----------------------------------------------------------------------------- leitores


def ler_gitleaks(dados, analise: Analise, dir_relatorios: Path) -> list[Achado]:
    if not isinstance(dados, list):
        raise ValueError("formato inesperado: esperava uma lista")
    commits = dir_relatorios / "gitleaks-commits.txt"
    if commits.exists():
        analise.quantidade = int(commits.read_text().strip())
        analise.cobertura = f"{analise.quantidade} commits (todas as refs)"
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
    analise.quantidade = len(escaneados)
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
    analise.quantidade = pacotes
    analise.cobertura = f"{pacotes} pacotes"
    return achados


def ler_sbom(dados, analise: Analise, _dir: Path) -> list[Achado]:
    componentes = dados.get("components", [])
    analise.quantidade = len(componentes)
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
    analise.quantidade = len(alvos)
    analise.cobertura = "; ".join(alvos) if alvos else "nenhum arquivo de IaC reconhecido"
    return achados


# relatório esperado -> (categoria, ferramenta, leitor, chave do mínimo de cobertura)
ESPERADOS = {
    "gitleaks.json": ("secrets", "gitleaks", ler_gitleaks, "gitleaks_commits_min"),
    "semgrep.json": ("sast", "semgrep", ler_semgrep, "semgrep_arquivos_min"),
    "sbom-backend.json": ("sca", "cyclonedx (SBOM backend)", ler_sbom, "sbom_componentes_min"),
    "trivy-sca-backend.json": ("sca", "trivy (backend)", lambda d, a, p: ler_trivy_vuln(d, a, p, "backend"), None),
    "trivy-sca-frontend.json": ("sca", "trivy (frontend)", lambda d, a, p: ler_trivy_vuln(d, a, p, "frontend"), None),
    "trivy-iac.json": ("iac", "trivy config", ler_trivy_iac, "iac_arquivos_min"),
}


# ----------------------------------------------------------------------------- política


def carregar_toml(caminho: Path) -> dict:
    with caminho.open("rb") as arquivo:
        return tomllib.load(arquivo)


def validar_politica(politica: dict) -> list[str]:
    erros = []
    for categoria in CATEGORIAS:
        bloquear = politica.get(categoria, {}).get("bloquear")
        if not isinstance(bloquear, list) or any(s not in SEVERIDADES for s in bloquear):
            erros.append(f"policy: [{categoria}].bloquear ausente ou com severidade desconhecida")
    return erros


def carregar_excecoes(dados: dict, politica: dict, hoje: date) -> list[Excecao]:
    validade_maxima = politica.get("excecoes", {}).get("validade_maxima_dias", 60)
    excecoes = []
    for bruta in dados.get("excecao", []):
        excecao = Excecao(dados=bruta)
        faltando = [c for c in CAMPOS_EXCECAO if not bruta.get(c)]
        if faltando:
            excecao.erros.append(f"campos obrigatórios ausentes: {', '.join(faltando)}")
        if bruta.get("categoria") and bruta["categoria"] not in CATEGORIAS:
            excecao.erros.append(f"categoria desconhecida: {bruta['categoria']}")
        if bruta.get("classificacao") and bruta["classificacao"] not in CLASSIFICACOES:
            excecao.erros.append(f"classificação inválida: {bruta['classificacao']}")
        try:
            criada = date.fromisoformat(str(bruta.get("criada_em")))
            expira = date.fromisoformat(str(bruta.get("expira_em")))
            if expira < criada:
                excecao.erros.append("expira_em anterior a criada_em")
            elif (expira - criada).days > validade_maxima:
                excecao.erros.append(f"validade maior que {validade_maxima} dias")
            excecao.vencida = expira < hoje
        except ValueError:
            excecao.erros.append("datas inválidas (use AAAA-MM-DD)")
        excecoes.append(excecao)
    return excecoes


def excecao_para(achado: Achado, excecoes: list[Excecao]) -> Excecao | None:
    for excecao in excecoes:
        d = excecao.dados
        if d.get("id") == achado.id and d.get("categoria") == achado.categoria and achado.local.startswith(d.get("local", "\0")):
            return excecao
    return None


def aplicar_politica(achados: list[Achado], politica: dict, excecoes: list[Excecao]) -> None:
    for achado in achados:
        if achado.severidade not in politica.get(achado.categoria, {}).get("bloquear", []):
            achado.decisao = "aviso"
            continue
        excecao = excecao_para(achado, excecoes)
        if excecao is None:
            achado.decisao = "bloqueia"
        elif excecao.vencida:
            excecao.usada = True
            achado.decisao = "bloqueia"
            achado.excecao = f"exceção vencida em {excecao.dados['expira_em']}"
        else:
            excecao.usada = True
            achado.decisao = "excecao"
            achado.excecao = f"{excecao.dados['classificacao']}, válida até {excecao.dados['expira_em']}"


# ----------------------------------------------------------------------------- execução


def avaliar(dir_relatorios: Path, resultado_jobs: dict, politica: dict) -> tuple[list[Analise], list[Achado]]:
    minimos = politica.get("cobertura", {})
    analises: list[Analise] = []
    achados: list[Achado] = []
    for nome, (categoria, ferramenta, leitor, chave_minimo) in ESPERADOS.items():
        analise = Analise(categoria=categoria, ferramenta=ferramenta, relatorio=nome)
        analise.minimo = minimos.get(chave_minimo) if chave_minimo else None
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
        job = resultado_jobs.get(categoria, {}).get("result")
        if job and job != "success":
            analise.problema = f"job '{categoria}' terminou como '{job}'"
        elif analise.minimo is not None and (analise.quantidade or 0) < analise.minimo:
            analise.problema = f"cobertura abaixo do mínimo ({analise.quantidade or 0} < {analise.minimo})"
        analise.valida = analise.problema is None
    return analises, achados


def tabela_severidades(achados: list[Achado]) -> list[str]:
    linhas = ["| Categoria | " + " | ".join(SEVERIDADES) + " | Total |", "|---" * (len(SEVERIDADES) + 2) + "|"]
    for categoria in CATEGORIAS:
        contagem = Counter(a.severidade for a in achados if a.categoria == categoria)
        linhas.append(
            f"| {categoria} | " + " | ".join(str(contagem.get(s, 0)) for s in SEVERIDADES) + f" | {sum(contagem.values())} |"
        )
    return linhas


def ordenar(achados: list[Achado]) -> list[Achado]:
    ordem = {s: i for i, s in enumerate(SEVERIDADES)}
    return sorted(achados, key=lambda a: (ordem.get(a.severidade, 9), a.categoria, a.local, a.id))


def resumo_markdown(
    veredito: str,
    analises: list[Analise],
    achados: list[Achado],
    excecoes: list[Excecao],
    erros_config: list[str],
    resultado_jobs: dict,
    politica: dict,
) -> str:
    bloqueantes = ordenar([a for a in achados if a.decisao == "bloqueia"])
    excetuados = ordenar([a for a in achados if a.decisao == "excecao"])
    avisos = [a for a in achados if a.decisao == "aviso"]

    explicacao = {
        "APROVADO": "Nenhum achado bloqueante sem exceção válida.",
        "BLOQUEADO": f"{len(bloqueantes)} achado(s) bloqueante(s) segundo a política.",
        "FALHA OPERACIONAL": "Ao menos uma análise não produziu resultado válido ou a configuração é inválida; "
        "o resultado não pode ser tratado como ausência de achados.",
    }[veredito]
    linhas = ["# Security gate", "", f"## Resultado: {veredito}", "", explicacao, ""]

    if erros_config:
        linhas += ["### Configuração inválida", ""] + [f"- {e}" for e in erros_config] + [""]

    limiares = ", ".join(f"{c}: {'/'.join(politica.get(c, {}).get('bloquear', [])) or '-'}" for c in CATEGORIAS)
    linhas += [f"Política: bloqueia {limiares}.", ""]

    if resultado_jobs:
        linhas += ["### Jobs", "", "| Job | Resultado |", "|---|---|"]
        linhas += [f"| {job} | {info.get('result')} |" for job, info in resultado_jobs.items()]
        linhas.append("")

    linhas += ["### Cobertura", "", "| Categoria | Ferramenta | Situação | Cobertura | Mínimo |", "|---|---|---|---|---|"]
    for a in analises:
        situacao = "válida" if a.valida else f"**{a.problema}**"
        linhas.append(f"| {a.categoria} | {a.ferramenta} | {situacao} | {a.cobertura} | {a.minimo if a.minimo is not None else '-'} |")

    linhas += ["", "### Achados por severidade", ""] + tabela_severidades(achados)
    linhas += [
        "",
        f"Decisão: **{len(bloqueantes)} bloqueiam**, {len(excetuados)} com exceção válida, {len(avisos)} abaixo do limiar (aviso).",
    ]

    if bloqueantes:
        linhas += ["", "### Achados que bloqueiam", "", "| Severidade | Categoria | ID | Local | Escopo | Correção | Obs. |", "|---|---|---|---|---|---|---|"]
        for a in bloqueantes:
            linhas.append(
                f"| {a.severidade} | {a.categoria} | {a.id} | `{a.local}` | {a.escopo} | {a.correcao or 'sem correção'} | {a.excecao or ''} |"
            )

    if excetuados:
        linhas += ["", "### Achados aceitos por exceção", "", "| Severidade | ID | Local | Exceção |", "|---|---|---|---|"]
        for a in excetuados:
            linhas.append(f"| {a.severidade} | {a.id} | `{a.local}` | {a.excecao} |")

    vencidas = [e for e in excecoes if e.vencida]
    sem_uso = [e for e in excecoes if not e.usada and not e.erros]
    if vencidas or sem_uso:
        linhas += ["", "### Exceções a revisar", ""]
        linhas += [f"- Vencida: {e.rotulo}, expirou em {e.dados.get('expira_em')}" for e in vencidas]
        linhas += [f"- Sem achado correspondente (pode ser removida): {e.rotulo}" for e in sem_uso]

    return "\n".join(linhas) + "\n"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("--relatorios", type=Path, required=True)
    parser.add_argument("--saida", type=Path)
    parser.add_argument("--politica", type=Path, default=DIRETORIO_PADRAO / "policy.toml")
    parser.add_argument("--excecoes", type=Path, default=DIRETORIO_PADRAO / "exceptions.toml")
    parser.add_argument("--hoje", type=date.fromisoformat, default=date.today(), help="data de referência (testes)")
    args = parser.parse_args()

    erros_config: list[str] = []
    try:
        politica = carregar_toml(args.politica)
        erros_config += validar_politica(politica)
    except (OSError, tomllib.TOMLDecodeError) as erro:
        politica = {}
        erros_config.append(f"policy: não foi possível ler {args.politica.name} ({erro})")
    try:
        excecoes = carregar_excecoes(carregar_toml(args.excecoes), politica, args.hoje)
    except (OSError, tomllib.TOMLDecodeError) as erro:
        excecoes = []
        erros_config.append(f"exceptions: não foi possível ler {args.excecoes.name} ({erro})")
    for excecao in excecoes:
        erros_config += [f"exceção {excecao.rotulo}: {e}" for e in excecao.erros]

    resultado_jobs = json.loads(os.environ.get("RESULTADO_JOBS") or "{}")
    analises, achados = avaliar(args.relatorios, resultado_jobs, politica)
    aplicar_politica(achados, politica, [e for e in excecoes if not e.erros])

    if erros_config or any(not a.valida for a in analises):
        veredito, codigo = "FALHA OPERACIONAL", 2
    elif any(a.decisao == "bloqueia" for a in achados):
        veredito, codigo = "BLOQUEADO", 1
    else:
        veredito, codigo = "APROVADO", 0

    resumo = resumo_markdown(veredito, analises, achados, excecoes, erros_config, resultado_jobs, politica)
    destino = os.environ.get("GITHUB_STEP_SUMMARY")
    if destino:
        with open(destino, "a", encoding="utf-8") as arquivo:
            arquivo.write(resumo)
    print(resumo)

    if args.saida:
        args.saida.parent.mkdir(parents=True, exist_ok=True)
        args.saida.write_text(
            json.dumps(
                {
                    "veredito": veredito,
                    "data_referencia": args.hoje.isoformat(),
                    "analises": [asdict(a) for a in analises],
                    "achados": [asdict(a) for a in achados],
                    "erros_configuracao": erros_config,
                },
                ensure_ascii=False,
                indent=2,
            ),
            encoding="utf-8",
        )

    print(f"Security gate: {veredito}", file=sys.stderr)
    return codigo


if __name__ == "__main__":
    sys.exit(main())
