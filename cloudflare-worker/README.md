# Pausaí Sync Worker

Worker Cloudflare + D1 para sincronização de backups do app Pausaí.

## Endpoints

| Método | Rota | Descrição |
|--------|------|-----------|
| GET | `/health` | Health check (`{ ok, time }`) |
| POST | `/register` | Cria conta (`{ email, password }` → `{ token }`) |
| POST | `/login` | Login (`{ email, password }` → `{ token }`) |
| PUT | `/backup` | Envia backup (bearer token). Aceita envelope JSON cifrado. |
| GET | `/backup` | Baixa o backup. Retorna 404 se não existir. |
| GET | `/backup/meta` | Retorna `{ updatedAt }` do backup da conta. |
| POST | `/logout` | Invalida o token atual. |

## Deploy

1. Crie o banco D1 e execute `schema.sql`:
   ```bash
   wrangler d1 create pausa-sync
   wrangler d1 execute pausa-sync --file=schema.sql
   ```
2. Ajuste `database_id` em `wrangler.toml`.
3. (Opcional) Permita uma origem web via variável `ALLOWED_ORIGIN` — o app Android não precisa de CORS.
4. Publique: `wrangler deploy`.

Há um Cron Trigger diário (`0 4 * * *`) que remove sessões expiradas.

## Segurança

- Tokens de sessão são guardados como hash SHA-256; o token bruto só existe no cliente.
- Senhas com PBKDF2-SHA256 (210k iterações) e sal único.
- Rate limit por IP/rota (auth: 10/5 min; backup: 60/5 min por usuário), com limpeza de chaves expiradas.
- E-mails são aparados e normalizados para minúsculas.
- Erros sempre em JSON (`{ "error": "..." }`); exceções inesperadas retornam 500 em JSON.
- `PUT /backup` retorna 409 se o backup no servidor for mais novo que o cliente (`X-Backup-Updated-At`).
- Limite de corpo: 1 MB (medido em bytes UTF-8).

## Observação sobre versões

A partir da v1.3.0 do app, o token é hasheado no banco. Sessões antigas (da v1.2.0) ficam inválidas e o usuário precisa entrar novamente.
