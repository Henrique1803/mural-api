# mural-api

API REST de um mural de recados: usuários se cadastram, fazem login (JWT) e publicam recados curtos.
O autor de um recado (ou um administrador) pode removê-lo.

Aplicação-alvo do trabalho prático de **INE5429 — Segurança em Computação (UFSC)**, sobre
implementação e análise crítica de um pipeline DevSecOps.

## Tecnologias

- Java 17, Spring Boot 3.5 (Web, Security, OAuth2 Resource Server, Data JPA, Validation, Actuator)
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

Testes unitários: `mvn test`.

## Decisões de segurança já presentes

- Nenhum segredo versionado: chaves JWT em `keys/` e senhas em `.env`, ambos no `.gitignore` e no `.dockerignore`.
- Sem credencial padrão de administrador: o admin só é criado se `ADMIN_USERNAME`/`ADMIN_PASSWORD` forem definidos.
- Autorização por objeto no backend para exclusão de recados (coberta por testes unitários).
- Respostas nunca expõem o hash da senha; erros sem stack trace.
- Container sem root, com sistema de arquivos somente leitura, sem capabilities e com `no-new-privileges`.
- Banco acessível só pela rede interna do compose; API publicada apenas em `127.0.0.1`.

## Origem do código e uso de IA

- Baseado no projeto pessoal do autor `SpringSecurity` (API com Spring Security e JWT), reescrito para este
  trabalho: domínio renomeado (tweet → recado), remoção de segredos e credenciais fixas, novos endpoints de
  leitura, validação de entrada, tratamento de erros, testes e containerização.
- Adaptação feita com apoio do Claude Code (Anthropic) e revisada pelo autor.
