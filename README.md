# Point — "O que temos pra hoje?"

Monorepo com `backend/` (Java 21 + Spring Boot 3.5) e `frontend/` (React + TypeScript + Vite + Tailwind 4 + Framer Motion). Contexto de produto e regras: [CLAUDE.md](CLAUDE.md).

## Rodando localmente

```bash
docker compose up -d                       # Postgres 17 em localhost:5432
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=local   # API em :8080 (Flyway cria o schema)
cd frontend && npm install && npm run dev  # Web em :5173 (proxy /api -> :8080)
```

Testes do backend: `cd backend && ./mvnw test`.

## Banco (Supabase)

O schema vive em `backend/src/main/resources/db/migration/` e é aplicado pelo Flyway no boot. Para Supabase, aponte `POINT_DB_URL` para a conexão direta ou para o **Session pooler** (veja `.env.example`). As tabelas ficam com RLS habilitado e sem políticas: a Data API do Supabase não as expõe; só o backend acessa.

## Autenticação

E-mail e senha com hash `{bcrypt}` (via `DelegatingPasswordEncoder`). A API devolve um JWT HS256 (`sub` = id do usuário, `roles`, `username`, `iss`) com validade `POINT_JWT_TTL` (padrão 24h). Envie o token como `Authorization: Bearer <token>`.

| Endpoint | Auth | Erros |
|---|---|---|
| `POST /api/auth/register` `{ name, username, email, password }` → 201 | pública | 400 validação · 409 `EMAIL_ALREADY_REGISTERED` / `USERNAME_TAKEN` |
| `POST /api/auth/login` `{ email, password }` → 200 | pública | 401 `INVALID_CREDENTIALS` |
| `GET /api/auth/me` | JWT | 401 |

No frontend, as telas ficam em `/entrar` e `/cadastro`; a sessão (token + usuário) é guardada no `localStorage` e exposta por `useAuth()` (`features/auth`). Para voltar a uma página depois do login, navegue para `/entrar` com `state: { from: "/caminho" }`.

## Chat: regra de abertura/fechamento

Fonte única da verdade: `OperatingHoursCalculator` (pura) + `OperatingHoursService` (carrega dados).

1. Noites candidatas para o instante `agora` (no fuso do estabelecimento): **ontem** e **hoje**.
2. Horário de cada noite = exceção da data (`establishment_hour_overrides`), senão o padrão do dia da semana, senão fechado.
3. Janela `[abertura, fechamento)`; se `closes_next_day`, o fechamento é no dia seguinte.
4. Aberto → a mensagem é gravada na `operational_date` da noite da janela. Fechado → `403 CHAT_CLOSED`.
5. Fechado de madrugada (antes das 06:00) a data operacional continua sendo a da noite anterior, para leitura do histórico.

Mensagens nunca são apagadas fisicamente (moderação usa `is_deleted`). Se o autor excluir a conta, a mensagem fica com `author: null`.

## Estabelecimentos

| Endpoint | Auth |
|---|---|
| `GET /api/establishments?page=&size=` | pública — assinaturas `ACTIVE`/`TRIAL`, ordem alfabética, cada item com `status` do chat |
| `GET /api/establishments/{id}` | pública — nome, categoria, faixa de preço, cidade e `status` |

No frontend, o chat fica em `/estabelecimentos/:id/chat` (exige login; sem sessão vai para `/entrar` e volta depois).

| Endpoint | Auth |
|---|---|
| `GET /api/establishments/{id}/chat/status` | pública |
| `GET /api/establishments/{id}/chat/messages?date=&cursor=&size=` | pública — mais recentes primeiro; `cursor` = `nextCursor` da página anterior (id da mensagem mais antiga) |
| `POST /api/establishments/{id}/chat/messages` `{ "content": "..." }` | JWT (`sub` = id do usuário) |
