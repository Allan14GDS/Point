# CONTEXTO DO PROJETO: POINT ("O que temos pra hoje?")

## 1. Visão Geral do Produto
O **Point** é uma plataforma sociocultural e de descoberta de vida noturna, bares, festas e eventos em tempo real, com a premissa central **"O que temos pra hoje?"**.
* **Problema que resolve:** Usuários em casa (ex.: numa sexta-feira à noite) querem decidir onde sair sem perder tempo se deslocando às cegas, sabendo de antemão o clima real de cada lugar (ex.: casa cheia, música alta, DJ vs. ambiente intimista, tranquilo, familiar), promoções da noite, atrações e se há amigos ou movimento no local. Também atende muito bem pessoas recém-chegadas na cidade/região.
* **Modelo de Negócio (Two-Sided Marketplace / B2B2C):**
  * **Consumidores (B2C):** Uso gratuito para descobrir locais dentro de um raio de distância, filtrar por perfil de ambiente/faixa de gasto, ver eventos futuros, fazer check-in estilo feed e participar do chat ao vivo do estabelecimento enquanto ele estiver aberto.
  * **Estabelecimentos / Investidores (B2B):** Assinantes recorrentes que pagam para divulgar seu espaço, agenda/programação diária e semanal, line-up (DJs, bandas), promoções (ex.: double caipirinha, mulher VIP até determinado horário) e cardápio via QR Code.

---

## 2. Estratégia de Plataforma & Stack Tecnológica
O projeto nasce como **Web Mobile-First (preparado para PWA)** para validação rápida e deploy contínuo, com arquitetura limpa e desacoplada para empacotamento futuro na **Apple App Store** e **Google Play Store** (via Capacitor ou wrapper nativo) e escala nacional para dezenas de milhares de usuários.

* **Backend:** Java 21 + Spring Boot 3.x (arquitetura modular por domínio, API REST stateless, Spring Security + JWT, Flyway para migrations).
* **Banco de Dados:** PostgreSQL (hospedado inicialmente no Supabase, mantendo compatibilidade total com PostgreSQL padrão/SQL/JDBC para portabilidade futura e uso de índices + `JSONB` onde apropriado).
* **Frontend:** React + TypeScript + Vite + Tailwind CSS + Framer Motion (UI moderna, mobile-first, micro-interações e animações fluidas).

---

## 3. Regras de Negócio e Funcionalidades do MVP

### 3.1. Autenticação, Perfil e Privacidade (LGPD)
* **Login tradicional:** E-mail e senha (com estrutura preparada para OAuth2/Google no futuro). Não depender de importação de amigos via API do Instagram/Facebook; permitir vincular `@instagram` apenas como campo de texto/link público no perfil do usuário e do estabelecimento.
* **Rede interna:** Usuários podem adicionar/seguir amigos dentro do próprio Point.
* **Preferências do usuário:** Raio de distância desejado (km), preferências de ambiente (ex.: agitado, música ao vivo, eletrônica/DJ, intimista, tranquilo, familiar) e faixa de gasto acessível (`$`, `$$`, `$$$`).
* **Privacidade e Geolocalização:** **NÃO** exibir localização GPS contínua nem mapa rastreando usuários em tempo real. O check-in funciona no estilo "Facebook antigo": o usuário seleciona o local onde está e publica um check-in no feed (podendo escolher entre **Público** ou **Anônimo**).

### 3.2. Descoberta ("O que temos pra hoje?") e Feed de Check-ins
* Tela principal exibe os estabelecimentos e eventos dentro do raio configurado, destacando os "points" mais movimentados/comentados do dia e banners de festas/eventos.
* Exibição de contagem de check-ins ativos/recentes no local, indicadores de clima reportados pelos usuários e presença de amigos (respeitando check-ins anônimos).
* **Eventos futuros:** Divulgação de festas e programações com antecedência (mínimo 7 dias antes), permitindo ao usuário marcar **"Tenho interesse"** ou **"Confirmar presença"**.

### 3.3. Chat por Estabelecimento com Fechamento Automático (Regra Crítica)
* Cada estabelecimento possui um **chat ativo por sessão/dia de funcionamento** para os usuários comentarem como está o ambiente naquele momento (lotação, estilo de música, energia do lugar).
* **Regra de Horário Padrão + Exceção por Data:**
  1. O dono do estabelecimento (assinante) configura o **horário padrão de abertura e fechamento por dia da semana** (ex.: sexta fecha às `02:00` da madrugada seguinte).
  2. O dono também pode cadastrar **exceções pontuais para datas específicas** (ex.: *"Nesta sexta tem DJ Areia, então o fechamento será estendido até 05:00"*).
  3. **Validação obrigatória no Backend:** O backend calcula o status `ABERTO` / `FECHADO` considerando o fuso horário do estabelecimento e a virada da madrugada (`00:00`–`06:00` pertencendo à noite operacional anterior), priorizando a exceção da data sobre o horário padrão.
  4. **Encerramento e Persistência:** No horário exato de fechamento, o chat é automaticamente encerrado/bloqueado para novas mensagens (`HTTP 403 / 422`), mas **todas as mensagens permanecem persistidas no PostgreSQL** para histórico, moderação e auditoria.

### 3.4. Painel B2B do Estabelecimento Assinante
* Controle de status de assinatura do estabelecimento (ex.: `ACTIVE`, `TRIAL`, `PAST_DUE`, `CANCELED` — apenas estabelecimentos com assinatura ativa aparecem em destaque/publicam agenda).
* Gestão de perfil do local (nome, endereço, coordenadas lat/lng para cálculo de raio, categoria, faixa de preço, fotos, `@instagram`).
* Gestão de **horário padrão semanal** e **exceções de horário por data**.
* Publicação de **agenda/cronograma da noite e próximos dias** (atrações, DJs, bandas, promoções como *double caipirinha*, listas VIP com horário limite).
* **Cardápio via QR Code:** Cadastro de itens/categorias de cardápio (ou link/arquivo) e geração de QR Code único vinculado à página pública do cardápio do estabelecimento no Point.

---

## 4. Modelagem Inicial Sugerida (PostgreSQL)
1. `users`: `id`, `name`, `username`, `email`, `password_hash`, `instagram_handle`, `role` (`USER`, `ESTABLISHMENT_OWNER`, `ADMIN`), `preferences` (`JSONB`: raio, ambientes, faixa de gasto), `created_at`.
2. `friendships`: `id`, `requester_id`, `addressee_id`, `status` (`PENDING`, `ACCEPTED`), `created_at`.
3. `establishments`: `id`, `owner_id`, `name`, `slug`, `description`, `category`, `price_tier`, `address`, `neighborhood` (bairro, nullable; exibido nos cards e usado na busca), `city`, `state`, `latitude`, `longitude`, `timezone` (IANA, ex.: `America/Recife`; base do cálculo ABERTO/FECHADO), `ambience_tags` (`JSONB` array, ex.: `["agitado","musica_ao_vivo"]`), `menu_url` (cardápio externo, opcional), `instagram_handle`, `subscription_status`, `created_at`.
4. `establishment_regular_hours`: `id`, `establishment_id`, `day_of_week` (0-6), `open_time`, `close_time`, `closes_next_day` (boolean), `is_closed` (boolean).
5. `establishment_hour_overrides`: `id`, `establishment_id`, `override_date` (date), `open_time`, `close_time`, `closes_next_day` (boolean), `is_closed` (boolean), `reason` (ex.: "Especial DJ Areia").
6. `events_and_promos`: `id`, `establishment_id`, `title`, `description`, `type` (`EVENT`, `LINEUP`, `PROMO`), `starts_at`, `ends_at`, `banner_url`, `created_at`.
7. `event_rsvps`: `id`, `event_id`, `user_id`, `status` (`INTERESTED`, `CONFIRMED`), `created_at`.
8. `checkins`: `id`, `user_id`, `establishment_id`, `operational_date`, `is_anonymous` (boolean), `vibe_tags` (`JSONB`: ex. `["animado", "musica_alta"]`), `caption`, `created_at`.
9. `chat_messages`: `id` (**`BIGINT GENERATED ALWAYS AS IDENTITY`**, usado como cursor da paginação), `establishment_id`, `user_id` (**nullable, `ON DELETE SET NULL`**), `operational_date`, `content`, `is_deleted` (boolean, soft delete) + `deleted_at`, `created_at` *(indexado por `(establishment_id, operational_date, id DESC)`)*.
   * **Cursor pagination:** o cursor é o `id` da mensagem mais antiga já recebida (`nextCursor`); ordenação por `id DESC`. Nunca paginar chat por offset.
   * **Soft delete + LGPD:** mensagens nunca são apagadas fisicamente (moderação usa `is_deleted`). Se o usuário excluir a conta, `user_id` vira `NULL` e a mensagem permanece no histórico (autor exibido como "Conta removida").
10. `menu_items`: `id`, `establishment_id`, `category`, `name`, `description`, `price`, `is_available`, `sort_order`.

---

### 4.1. Regras transversais já implementadas (não regredir)
* **Assinatura:** só `ACTIVE` e `TRIAL` aparecem na listagem, abrem `GET /api/establishments/{id}` e aceitam mensagens no chat. `PAST_DUE`/`CANCELED` → **HTTP 403 `SUBSCRIPTION_INACTIVE`** no detalhe e no envio. A leitura do histórico do chat continua permitida.
* **Chat público para leitura:** `GET /api/establishments/**` é público; o frontend permite abrir `/estabelecimentos/:id/chat` sem login. Deslogado, o envio fica bloqueado com CTA para `/entrar` com `state.from`.
* **Fuso do estabelecimento:** o backend expõe `timezone` (IANA) no resumo do local e o frontend formata horários do status/badge **nesse fuso**, nunca no do aparelho.
* **Noite operacional (regra única):** corte às 06:00 no fuso do local, aberto ou fechado, inclusive 24h e sessões iniciadas depois da meia-noite; nunca volta atrás. Sessão que passa das 06:00 muda de noite às 06:00. `OperatingWindow.operationalDate` é só a data da grade/exceção (usada no `tonightOverride` enquanto aberto).
* **Erros e segurança:** `DispatcherType.ERROR` é liberado (erro não tratado = 500, não 401). Token inválido/expirado = 401 também em rota pública. Login com senha > 72 bytes = 401 `INVALID_CREDENTIALS`. `page` tem teto (`common/web/Pages`). `endsAt` de evento ≤ agora + 366 dias (`INVALID_PERIOD`). Fuso só IANA de região/cidade (sem `Etc/*`). Alterações de grade/exceção travam a linha do local (`OwnerAccess.requireManageableForUpdate`).
* **Sem N+1:** a listagem carrega horários padrão e exceções da página em lote (`OperatingHoursService.statusesAt`, 2 consultas).
* **Check-in:** `POST /api/establishments/{id}/checkins` (autenticado, corpo `{anonymous}`; ausente = público) e `GET .../checkins/summary` (público; com token informa o check-in do usuário). Exige assinatura `ACTIVE`/`TRIAL` (403 `SUBSCRIPTION_INACTIVE`) e local **aberto** (403 `ESTABLISHMENT_CLOSED`). A `operational_date` vem do `OperatingHoursService` no fuso do local (01:30 de sábado = noite de sexta). Segundo check-in na mesma noite → **409 `ALREADY_CHECKED_IN`** (pré-checagem + tradução da constraint `uq_checkins_user_place_night` em corrida). Anônimo conta na lotação, mas nenhuma API expõe a identidade. A descoberta (`GET /api/establishments[/{id}]`) devolve `checkinCount`, `checkedIn` e `checkedInAnonymously`, calculados em lote. Opcionalmente leva a **vibe da noite**: `vibeTags` (até 3, vocabulário fechado `VibeTags.ALLOWED`: animado, lotado, tranquilo, vazio, musica_alta, musica_ao_vivo, dj, intimista, familiar, fila, promocao → 400 `INVALID_VIBE_TAG` / `TOO_MANY_VIBE_TAGS`) e `caption` (até 280 → 400 `CAPTION_TOO_LONG`). O frontend espelha o vocabulário em `features/checkin/vibes.ts`: mudar um lado exige mudar o outro.
* **Descoberta (`GET /api/establishments`):** query params opcionais `q` (trecho do nome, bairro ou cidade; case-insensitive, `%`/`_` literais, máx. 80 → 400 `INVALID_QUERY`), `category` (enum, 400 `INVALID_CATEGORY`), `openNow=true`, `city` e `state`, mais `page`/`size`. `city` é **igualdade** ignorando caixa, acentos e espaços sobrando nos dois lados (funções nativas do Postgres, sem `unaccent`; máx. 100 → 400 `INVALID_CITY`); `state` é a UF com 2 letras, case-insensitive, com ou sem `city` (400 `INVALID_STATE`); sem `state`, a cidade vale em qualquer UF; em branco = sem filtro. **Ordenação fixa:** abertos agora → mais check-ins na noite operacional vigente → nome A-Z. O aberto/fechado e a noite dependem do fuso/exceções de cada local, então o backend filtra no banco (assinatura, `category`, `q`, `city`, `state`), calcula status e contagem **em lote** (4 consultas, sem N+1), ordena em memória e pagina. Adequado para uma cidade/região; em escala nacional, materializar o status (cache/job) e ordenar no banco. A busca `q` não ignora acentos (evolução: `unaccent` + `pg_trgm`).
* **Página do point (`GET /api/establishments/{id}`):** além do resumo, devolve `description`, `address`, `instagramHandle`, `menuUrl`, `regularHours` (sempre 7 linhas, 0=domingo; dia sem linha = fechado; horários são relógio de parede do local) e `tonightOverride` (exceção da **noite operacional vigente**, ex.: "Especial DJ Areia"; nulo se não houver). O frontend destaca a linha da noite atual pela `operationalDate` (madrugada = noite anterior).
* **Feed "Como está agora" (`GET /api/establishments/{id}/checkins?page&size`, público):** só check-ins **não anônimos** da noite vigente (mais recentes primeiro; `username`, `name`, `createdAt` com o offset do fuso do local, `vibeTags`, `caption`) + resumo: `totalCount`, `anonymousCount` e `topVibes` (top 5, anônimos entram só no agregado). Identidade e legenda de anônimos nunca saem em nenhuma API.
* **Frontend:** Home (`/`) com busca (debounce), chips "Abertos agora"/categorias e selo "Bombando" apenas no point aberto com mais gente (se o movimento for alto); o card inteiro abre `/estabelecimentos/:id` (check-in e chat ficam só na página do point) e mostra evento apenas se estiver rolando ou começar hoje. A cidade ativa (padrão Guarapari, ES; `features/discovery/city.ts`, salva no `localStorage`) aparece na pílula de busca e no header; vai como `city`/`state` para a API (o filtro é do backend). Trocar de cidade recarrega da página 0 com skeleton, sem mostrar cards da cidade anterior. Laranja (`brand`) é a cor de destaque (logo, ações primárias, estados ativos e sinais de tempo real; também o "para hoje?" do título). A abertura do título alterna a cada visita entre "O que temos" e "Qual a boa". A página do point (`/estabelecimentos/:id`, pública) trata `403 SUBSCRIPTION_INACTIVE` com a tela "indisponível" e concentra check-in com vibe/legenda, feed, grade de horários, cardápio (`menuUrl`, só http/https) e o botão do chat.
* **Agenda & RSVP (`com.point.api.event`):** usa as tabelas da V1 como estão (sem migration); o enum de RSVP é `INTERESTED`/`CONFIRMED` ("Tenho interesse"/"Eu vou"). **Vigente** = ainda não terminou; sem `ends_at`, presume-se 6h a partir do início. Todos os endpoints exigem assinatura `ACTIVE`/`TRIAL` (403 `SUBSCRIPTION_INACTIVE`).
  * `GET /api/establishments/{id}/events?page&size` (público): vigentes e futuros em ordem cronológica, paginado, com `interestedCount`, `confirmedCount` (contagem em lote, 3 consultas por página) e, com token, `myRsvpStatus`. Horários com o offset do fuso do local.
  * `PUT /api/establishments/{id}/events/{eventId}/rsvp` `{status}` (autenticado): registra ou **troca** o RSVP; repetir é idempotente; devolve o evento atualizado. É um **upsert atômico** (`ON CONFLICT (event_id, user_id)`), então requisições simultâneas nunca estouram a unique nem geram 500. Evento de outro estabelecimento → 404 `EVENT_NOT_FOUND`; evento encerrado → 409 `EVENT_ENDED`.
  * `DELETE .../rsvp` (autenticado): remove (idempotente, permitido após o fim do evento) e devolve o evento atualizado.
  * Descoberta: cada item de `GET /api/establishments` traz `featuredEvent` (`id`, `title`, `type`, `startsAt`, `endsAt`) = primeiro evento/promo vigente que começa nos próximos **7 dias**, buscado em lote só para os itens da página; `null` se não houver. No frontend, a página do point tem a seção "Agenda & Promos" (datas no fuso do local; clicar no status ativo cancela; deslogado vai para `/entrar` com `state.from`).
    * O cadastro de eventos pelo dono é feito no Painel B2B (abaixo); o seed local também cria eventos.
* **Agenda da cidade (`GET /api/events`, público, `com.point.api.event`):** eventos/promos **vigentes** de estabelecimentos `ACTIVE`/`TRIAL` (`PAST_DUE`/`CANCELED` nunca aparecem), em ordem cronológica, paginado (`page`/`size`, máx. 50). Filtros opcionais: `window` = `ALL` (padrão) | `TODAY` (começa hoje **ou já está rolando**) | `TOMORROW` | `WEEKEND` (sábado e domingo do fim de semana corrente; no domingo inclui o sábado anterior) — sempre calculados **no fuso IANA de cada estabelecimento** (400 `INVALID_WINDOW`) — e `type` = `EVENT` | `LINEUP` | `PROMO` (400 `INVALID_TYPE`). Cada item: o evento (`id`, `title`, `description`, `type`, `startsAt`/`endsAt` com offset do fuso do local, `bannerUrl`) + `establishmentId`, `establishmentName`, `establishmentCategory`, `neighborhood`, `city`, `timezone` + `interestedCount`, `confirmedCount` e, com token, `myRsvpStatus`. **Sem N+1:** 1 consulta nativa de ids (filtro, ordem e paginação no banco) + eventos + locais + contagens de RSVP + meu RSVP, constante com 2 ou 50 itens (coberto por teste de contagem de statements). O RSVP continua em `PUT/DELETE /api/establishments/{establishmentId}/events/{eventId}/rsvp`.
* **Cadastro concorrente:** violação dos índices únicos de e-mail/username vira `409 EMAIL_ALREADY_REGISTERED` / `409 USERNAME_TAKEN` (não 500). A senha é validada no DTO por **72 bytes UTF-8** (limite do BCrypt), não por caracteres.
* **Painel B2B (`com.point.api.owner`, `/api/owner/establishments/**`):**
  * **Acesso:** `@PreAuthorize` no controller exige role `ESTABLISHMENT_OWNER` ou `ADMIN` (USER → **403 `FORBIDDEN`** em JSON; anônimo → 401). A **posse é sempre checada no banco** (`OwnerAccess`, `owner_id` = usuário do token), inclusive para ADMIN (sem bypass): local de outro dono → 403 `FORBIDDEN`; inexistente → 404 `ESTABLISHMENT_NOT_FOUND`. Operações de **alteração** exigem assinatura `ACTIVE`/`TRIAL` (403 `SUBSCRIPTION_INACTIVE`, depois da checagem de posse); leituras continuam permitidas (`manageable` no detalhe).
  * `GET ""` (paginado: status operacional ao vivo, assinatura, check-ins da noite, eventos vigentes; tudo em lote) e `GET /{id}` (perfil + `regularHours` + `status`).
  * `PATCH /{id}`: parcial (campo nulo = mantém; texto vazio limpa os opcionais). Nome, descrição, bairro, endereço, `menuUrl` (http/https), `instagramHandle` (tira `@`), `ambienceTags` (agitado, musica_ao_vivo, eletronica_dj, intimista, tranquilo, familiar), `category`, `timezone` (IANA válido). O **slug nunca muda**. Erros: `INVALID_NAME/ADDRESS/CATEGORY/TIMEZONE/URL/INSTAGRAM/AMBIENCE_TAG`.
  * `PUT /{id}/hours` `{days:[...]}`: **substitui toda a grade**; dia ausente = fechado; `closesNextDay` é derivado (`close <= open`; 24h = open == close) e, se enviado, deve ser coerente; dia repetido/horário faltando → 400 `INVALID_HOURS`. Responde grade + status. Sem cache: vale na hora no chat/descoberta.
  * `GET/POST /{id}/overrides`, `DELETE /{id}/overrides/{date}`: POST é **upsert atômico por data** (201 cria / 200 atualiza); data entre ontem e +366 dias (`INVALID_DATE`); fechado ignora horários; DELETE idempotente (204).
  * `GET/POST /{id}/events`, `DELETE /{id}/events/{eventId}`: `startsAt`/`endsAt` são `LocalDateTime` no **fuso do local** (`INVALID_PERIOD`, `EVENT_IN_PAST`, `INVALID_URL`; máx. 366 dias); exclusão apaga RSVPs por cascade; evento de outro local → 404 `EVENT_NOT_FOUND`.
  * **Frontend (navegação):** rotas `/` (Início), `/agenda` (Agenda da cidade: hero, `SegmentedControl` Hoje/Amanhã/Fds/Todos, cartões-ingresso com RSVP direto, `state.from` para `/agenda` se deslogado, "Ver mais"), páginas do point, chat, auth e painel. No desktop (`md+`) o `AppHeader` tem a navegação Início/Agenda (indicador `layoutId`), pílula da cidade (padrão "Guarapari, ES"), "Meu Painel" (só `ESTABLISHMENT_OWNER`) e conta. No mobile (`< md`) o `MobileBottomNav` fixo (Início, Agenda, Painel p/ dono, Conta com sheet de nome/papel/Sair) some em `/estabelecimentos/:id/chat`, `/entrar` e `/cadastro`; as páginas reservam `pb-24 md:pb-12`. Ícones só `lucide-react` (zero emojis), fonte Plus Jakarta Sans.
  * **Frontend (painel):** `/painel` (lista) e `/painel/estabelecimentos/:id` (abas Resumo & Perfil, Horários & Exceções, Agenda & Promos; abas permanecem montadas) dentro de `RequireAuth roles={PANEL_ROLES}` (USER vê "Área exclusiva para donos"); atalho "Meu Painel" na Home só para `ESTABLISHMENT_OWNER`. Assinatura inativa → painel somente leitura.
* **Temas e identidade visual:**
  * Tema padrão `dark` (`#0A0B0F` + mapa isométrico 3D em SVG via `MapBackdrop.tsx`) e tema `light` (visual pôr do sol com `sunset-bg.webp`), persistido em `localStorage` (`point:theme`) e aplicado antes do React por script inline no `index.html` para evitar piscada.
  * `ThemeToggle` disponível em Home, Agenda, página do local (header no desktop e variante `overlay` sobre a capa no mobile), Login/Cadastro, Chat e Painel B2B (ausente apenas em telas de erro/indisponível).
  * Arquivos `*.test.*` excluídos da varredura do Tailwind em `frontend/src/styles/index.css` para não poluir o CSS de produção.

---

## 5. Diretrizes de Arquitetura & Escala
* Código limpo, modularizado por domínio (`com.point.api.<modulo>`).
* Índices compostos nas queries críticas (busca geográfica/cidade, feed de check-ins por data operacional, mensagens de chat por estabelecimento e data).
* Paginação obrigatória em todas as listagens (feeds, eventos, mensagens).
* Separação estrita entre DTOs de entrada/saída e Entidades JPA.
* **Fuso/horários — proibido `hibernate.jdbc.time_zone: UTC`:** essa propriedade desloca colunas `TIME` (`LocalTime`) pelo fuso da JVM e corrompe os horários de funcionamento. `Instant` ↔ `TIMESTAMPTZ` já é gravado em UTC sem ela. Não definir no `application*.yml`.
* **Seed local (cenário de demonstração: Guarapari - ES):** existe **somente** no profile `local` (`LocalDataSeeder`, idempotente, nunca ativo em produção). Tudo em `state = "ES"`, `city = "Guarapari"`, `timezone = "America/Sao_Paulo"`; o seed apaga os estabelecimentos antigos de exemplo (Bar do Zé, Pista 24h, Lounge Intimista, Boteco Inadimplente) se existirem.
  * **Bar da Praia** (`BAR`, Praia do Morro, `menuUrl`, agitado/música ao vivo): aberto 24h no seed (a noite vira às 06:00), exceção da próxima sexta "Especial DJ Areia", **9 check-ins** com vibe/legenda (3 anônimos → "Movimento alto"/Bombando) e conversa de 8 mensagens. Eventos: *Música ao vivo* (diário 19:00, 7h: sempre "Hoje"), *Dobradinha de caipirinha* (diário) e *Especial DJ Areia* (sexta).
  * **Bistrô da Orla** (`RESTAURANT`, Enseada Azul, `menuUrl`, intimista/tranquilo): 24h, 2 check-ins (→ "Tranquilo agora"), 5 mensagens. Eventos *Jantar acústico* (sempre **amanhã** 20:00) e *Noite de vinhos* (sábado 19:30).
  * **Praça & Cultura da Orla** (`LIVE_MUSIC`, Centro, familiar): aberta só das 09:00 às 18:00 (à noite aparece fechada, para testar o estado fechado). Eventos *Feira cultural* (sábado 10:00) e *Tarde de Jazz* (domingo 15:00).
  * **Bacutia Beach Club** (`BEACH_CLUB`, Praia de Bacutia, `menuUrl`, eletrônica/DJ): 24h, 5 check-ins (moderado), 6 mensagens. Eventos *Sunset com DJ* (diário 16:00) e *Pool party de sábado*.
  * **Castanheiras Pub** (`PUB`, Praia das Castanheiras, `menuUrl`, música ao vivo/intimista): 24h, 4 check-ins (moderado), 5 mensagens. Eventos *Double chopp* (PROMO diária 18:00) e *Rock acústico* (amanhã 21:00).
  * **Mirante Lounge** (`LOUNGE`, Peracanga, `menuUrl`, intimista/tranquilo): 24h, 1 check-in (tranquilo). Evento *Noite de coquetelaria* (sábado 20:00). Seis points ativos; pelo menos 4 abertos a qualquer hora.
  * **Quiosque Atlântico** (`BAR`, Meaípe): `PAST_DUE` (fora da vitrine e da agenda da cidade; 403 `SUBSCRIPTION_INACTIVE` no detalhe/chat). Todos os 7 locais pertencem a `dono@point.local`.
  * Totais: 12 eventos/promos sempre vigentes (reexecutar reagenda os já encerrados), 45 RSVPs, 21 check-ins e 24 mensagens de chat na noite vigente (conversa idempotente: só é reescrita se a noite tiver menos mensagens que o roteiro). **Ana não tem RSVP, check-in nem mensagem.** Usuários (12): `ana@point.local` / `dono@point.local`, senha `point-local-123` (mais Beto, Carla, Davi, Lucas, Mariana, Rafael, Juliana, Tiago, Camila e Bruno, todos `<nome>@point.local`).

## 6. Fluxo de Trabalho, Qualidade e PR

### 6.1. Regras obrigatórias de execução
1. **Escopo cirúrgico:** uma tarefa por vez, um PR por tarefa. Fazer a menor alteração limpa que resolve o pedido, sem refatorações não solicitadas. Se a tarefa contradisser o código atual, **parar e perguntar** antes de editar.
2. **Test-first em correções de bug:** confirmar no código atual que o problema existe (se não existir, parar e avisar) → escrever primeiro o teste que falha por causa do bug → aplicar a correção mínima → provar que passa. Nunca entregar teste que passaria mesmo sem a correção.
3. **Testes em toda mudança:** toda nova regra de negócio, endpoint, validação ou fluxo crítico deve vir acompanhada de testes automatizados determinísticos (sem dependência instável de relógio/fuso nem chamadas externas reais).
4. **Saída real das verificações (nunca dizer apenas "passou"):** reportar sempre os números reais obtidos:
   * Backend: `cd backend && ./mvnw test`. **Os testes de integração exigem Docker ativo (`Skipped: 0`)**. Se o Docker estiver desligado e a integração for pulada, avisar explicitamente e não considerar a tarefa validada.
   * Frontend: `cd frontend && npm run typecheck && npm test && npm run build`.
5. **Segurança, segredos e privacidade:** nunca incluir segredos, credenciais ou dados reais de usuários/clientes em código, testes, logs, prompts ou PRs (usar apenas variáveis de ambiente e dados fictícios). Autenticação, papéis (`@PreAuthorize`), posse (`OwnerAccess`) e assinatura devem ser sempre validados no backend, nunca apenas na tela. Nunca engolir erros silenciosamente nem expor stack traces ou mensagens internas de banco ao navegador.
6. **Banco de dados e migrations (Flyway):** toda mudança de schema vira uma **nova migration** em `backend/src/main/resources/db/migration/` (nunca editar migrations já aplicadas). Revisar impactos de `ON DELETE`, índices duplicados e concorrência. Nunca rodar scripts diretamente no banco de produção sem aprovação explícita, prévia testada e plano de rollback.

### 6.2. Git, validação manual e abertura de PR
* **Branch antes de editar:** a branch da task é criada antes de qualquer edição (a partir da `main` limpa). Commit, push e PR continuam só após a validação manual do desenvolvedor.
* **Fluxo em duas etapas com portão humano obrigatório:**
  1. **Implementação:** implementar, rodar toda a verificação e entregar o resumo técnico, a saída real dos testes, os pontos para teste manual e o **texto do PR já preenchido** no modelo da seção 6.3. **Parar aqui: não executar `git commit`, `git push` nem abrir PR.**
  2. **Abertura do PR:** **somente após o desenvolvedor testar e validar manualmente e autorizar explicitamente** (ex.: *"testei, pode abrir o PR"*), o Claude pode atualizar a branch, commitar, fazer push e abrir o PR usando o texto aprovado.
* **Proibições absolutas:** o Claude **nunca** faz merge na `main`, **nunca** executa deploy e **nunca** altera o banco de produção.

### 6.3. Modelo padrão de PR

```markdown
## Resumo
<o que o PR resolve, em 1 a 3 frases>

## Causa confirmada
<apenas para correções de bug: causa raiz com `arquivo:linha`>

## O que mudou
- <mudança por arquivo ou módulo>

## Como foi testado
- Teste que falhava antes e passa agora: <classe/arquivo e nome do teste>
- Backend (`./mvnw test`): Tests run: <n>, Failures: <n>, Errors: <n>, Skipped: <n>
- Frontend `typecheck`: <resultado>
- Frontend `npm test`: <n> testes, <n> falhas
- Frontend `build`: <resultado>
- Validação manual: <passos e resultado>

## Banco de dados
- [ ] Não altera o banco
- [ ] Altera o banco
  - Migration: <nome>
  - Onde foi testada: <ambiente>
  - Rollback: <como reverter>

## Riscos e como voltar atrás
<riscos e passos para reverter>

## Pontos de atenção / Não testado
<o que o revisor precisa olhar e o que ficou sem teste>
```

### 6.4. Checklist interno de revisão do diff (não vai no texto do PR)
Conferir no diff antes de entregar a tarefa (auto-revisão do agente ou revisão no Cursor):
- Todos os endpoints/consultas do painel e do usuário validam posse (`owner_id`), papel e assinatura no backend.
- Cálculos de data/hora usam o fuso IANA do estabelecimento e respeitam o corte às `06:00` (nunca fuso da JVM/navegador).
- Nenhuma listagem introduziu consulta N+1 ou ficou sem paginação segura.
- Todo teste novo de bug realmente falha se a correção for revertida.
- Não há mudança fora do escopo, `console.log` com dado sensível nem código de teste vazando no bundle/CSS de produção.
