# mural-frontend

Interface web do Mural, em React + TypeScript (Vite) com Tailwind CSS.

## Como rodar

Com a API no ar (`docker compose up -d` na raiz do repositório):

```bash
cd frontend
npm ci
npm run dev        # http://127.0.0.1:5173
```

O Vite repassa `/api/*` para `http://127.0.0.1:8080`. Para usar outra instância da API:
`MURAL_API=http://host:porta npm run dev`.

## Telas

| Tela | Funcionalidades |
|---|---|
| Acesso | Criar conta e entrar |
| Mural | Publicar recado (até 280 caracteres), listar com paginação, ver detalhes e excluir os próprios recados (administradores podem excluir qualquer um) |
| Usuários | Lista de usuários cadastrados, visível apenas para administradores |

A sessão é encerrada automaticamente quando expira, e a pessoa volta para a tela de acesso.
