# mural-api

API REST de um mural de recados: usuários se cadastram, fazem login (JWT) e publicam recados curtos.
O autor de um recado (ou um administrador) pode removê-lo.

Aplicação-alvo do trabalho prático de **INE5429 — Segurança em Computação (UFSC)**, sobre
implementação e análise crítica de um pipeline DevSecOps.

## Tecnologias

- Java 17, Spring Boot 4.1 (Web MVC, Security, OAuth2 Resource Server, Data JPA, Validation, Actuator)
- PostgreSQL 15
- Autenticação JWT assinada com RSA (chaves geradas localmente, fora do repositório)
- Docker / Docker Compose

## Endpoints

| Método | Caminho | Acesso | Descrição |
|---|---|---|---|
| POST | `/usuarios` | público | Cadastra usuário (perfil BASIC) |
| POST | `/login` | público | Retorna `accessToken` (JWT, 5 min) |
| GET | `/recados?pagina=0&tamanho=20` | autenticado | Lista recados (mais recentes primeiro, máx. 50 por página) |
| GET | `/recados/{id}` | autenticado | Detalha um recado |
| POST | `/recados` | autenticado | Publica recado (até 280 caracteres) |
| DELETE | `/recados/{id}` | autor ou ADMIN | Remove recado |
| GET | `/usuarios` | ADMIN | Lista usuários (sem hash de senha) |
| GET | `/actuator/health` | público | Health check |
| GET | `/v3/api-docs` | público, **só se `API_DOCS_ENABLED=true`** | Especificação OpenAPI (usada pelo DAST) |

## Como executar

```bash
./scripts/preparar-ambiente.sh   # gera keys/ (chaves JWT) e .env com senhas aleatórias
docker compose up --build -d
curl -s http://127.0.0.1:8080/actuator/health
```

Exemplo de fluxo:

```bash
curl -s -X POST http://127.0.0.1:8080/usuarios -H 'Content-Type: application/json' \
  -d '{"username":"maria","senha":"uma-senha-de-teste"}'
TOKEN=$(curl -s -X POST http://127.0.0.1:8080/login -H 'Content-Type: application/json' \
  -d '{"username":"maria","senha":"uma-senha-de-teste"}' | sed -E 's/.*"accessToken":"([^"]+)".*/\1/')
curl -s -X POST http://127.0.0.1:8080/recados -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"conteudo":"Olá, mural!"}'
curl -s http://127.0.0.1:8080/recados -H "Authorization: Bearer $TOKEN"
```

## Front-end

Em [`frontend/`](frontend/) há uma interface web em React + TypeScript para usar o mural:

```bash
cd frontend && npm ci && npm run dev   # http://127.0.0.1:5173, com a API já no ar
```

## Testes

| Comando | O que roda |
|---|---|
| `mvn test` | Testes unitários e da camada web com matriz de autorização (`*Test.java`) |
| `mvn verify` | Os anteriores + testes de integração (`*IntegrationTest.java`) com PostgreSQL real via Testcontainers; exige Docker |

Os testes de integração sobem a aplicação completa contra um container `postgres:15-alpine` e cobrem o fluxo
de ponta a ponta, autorização por objeto (BOLA, *Broken Object Level Authorization*: falha de autorização em nível de objeto), adulteração de JWT, unicidade no banco e cadastros concorrentes.
As chaves JWT dos testes são geradas a cada execução; nenhuma chave é versionada.

## Pipeline DevSecOps

O workflow [`.github/workflows/devsecops.yml`](.github/workflows/devsecops.yml) roda em push para `main`,
em pull requests e manualmente:

| Job | Ferramenta | O que analisa |
|---|---|---|
| `build-test` | Maven, npm | Testes unitários e de integração, build do front e SBOM CycloneDX do backend |
| `secrets` | Gitleaks | Histórico git completo (todas as refs) |
| `sast` | Semgrep | Código Java e TypeScript |
| `sca` | Trivy | SBOM do backend e `package-lock.json` do front (separando dependências de desenvolvimento) |
| `iac` | Trivy config | Dockerfile |
| `security-gate` | [`security/gate.py`](security/gate.py) | Aplica a política de bloqueio e publica o resumo da execução |

Os scanners não falham por encontrar problemas: só o `security-gate` decide, com base em
[`security/policy.toml`](security/policy.toml) (severidades que bloqueiam por categoria e cobertura mínima) e
[`security/exceptions.toml`](security/exceptions.toml) (exceções justificadas, com prazo de validade).
Relatório ausente ou inválido, job de análise com erro, cobertura abaixo do mínimo ou exceção mal preenchida é
tratado como **falha operacional** e reprova a execução (fail-closed).
As ferramentas são instaladas em versão fixa com conferência de SHA-256
([`scripts/ci/instalar-ferramenta.sh`](scripts/ci/instalar-ferramenta.sh)) e as actions são fixadas por SHA.

## Decisões de segurança já presentes

- Nenhum segredo versionado: chaves JWT em `keys/` e senhas em `.env`, ambos no `.gitignore` e no `.dockerignore`.
- Sem credencial padrão de administrador: o admin só é criado se `ADMIN_USERNAME`/`ADMIN_PASSWORD` forem definidos.
- Autorização por objeto no backend para exclusão de recados (coberta por testes unitários).
- Respostas nunca expõem o hash da senha; erros sem stack trace.
- Containers da aplicação e do banco sem root, com sistema de arquivos somente leitura, sem capabilities e com
  `no-new-privileges`; imagens base fixadas por digest. A imagem do banco ([`db/Dockerfile`](db/Dockerfile)) inicia
  direto como `postgres` e não inclui o `gosu`.
- Banco acessível só pela rede interna do compose; API publicada apenas em `127.0.0.1`.
