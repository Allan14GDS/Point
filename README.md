<div align="center">

<img src="frontend/public/images/point-icon.webp" alt="Logo do Point" width="140" />

# 📍 Point

### *"O que temos para hoje?"* 🌙

Descubra bares, festas e eventos perto de você e saiba o clima de cada lugar **antes de sair de casa**.

![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.5-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-4169E1?logo=postgresql&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![TypeScript](https://img.shields.io/badge/TypeScript-7-3178C6?logo=typescript&logoColor=white)
![Tailwind CSS](https://img.shields.io/badge/Tailwind_CSS-4-06B6D4?logo=tailwindcss&logoColor=white)
![Testes](https://img.shields.io/badge/Testes-403_passando-22C55E?logo=vitest&logoColor=white)

</div>

---

## 🤝 Sobre o projeto

O **Point** é uma aplicação desenvolvida sob contrato pela **CayOS** 🚀 — minha empresa de desenvolvimento de softwares, sistemas e aplicativos.

O projeto nasceu a partir de um lead que chegou até mim por **recomendação de uma pessoa que conheceu meu trabalho de perto**. Ele procurou a **CayOS** para tirar a ideia do papel com base sólida de engenharia e design, fechamos o contrato e hoje a plataforma está sendo construída ponta a ponta aqui. 💼✨

## 💡 O problema que resolvemos

É sexta à noite, você quer sair, mas não sabe para onde ir. 🤔 A casa está cheia ou vazia? Tem música ao vivo, DJ ou é um clima mais tranquilo? Está rolando alguma promoção agora?

O Point responde isso em tempo real para evitar deslocamento às cegas — ajudando tanto quem já conhece a região quanto quem 🧳 **acabou de chegar na cidade**.

## 🎯 Escopo da aplicação

A plataforma opera como um marketplace de dois lados (**B2B2C**):

### 🎉 Para quem quer sair (gratuito)

- 🔎 Descoberta de locais por nome, bairro, categoria, clima e filtro **"Abertos agora"**
- 🔥 Termômetro de movimento em tempo real com contagem de check-ins do dia
- ✅ Check-in público ou anônimo, com tags de vibe e legenda da noite
- 💬 Chat ao vivo de cada estabelecimento, aberto apenas durante o funcionamento
- 📅 Agenda da cidade com confirmação de presença (*"Tenho interesse"* e *"Eu vou"*)
- 🍹 Promoções, atrações e cardápio do local
- 🌗 Experiência completa em **Modo Escuro** (mapa urbano 3D isométrico) e **Modo Claro**

### 🏪 Para estabelecimentos (assinatura)

- 📝 Gestão completa do perfil do estabelecimento
- 🕒 Grade semanal de horários, suporte a virada de madrugada, modo 24h e exceções por data (ex.: *"Hoje vai até 05:00"*)
- 🎧 Publicação de eventos, atrações, line-ups e promoções
- 💳 Controle de visibilidade atrelado ao status da assinatura

### 🗺️ Próximos passos no roadmap

- 👥 Rede de amigos dentro do Point
- 🎚️ Preferências personalizadas de raio, ambiente e faixa de gasto
- 📱 QR Code integrado ao cardápio
- 🔐 Login social com Google (OAuth2)
- 📲 Publicação na App Store e Google Play

> 🔒 **Privacidade desde a arquitetura (LGPD):** o Point não rastreia a localização de usuários. Não existe mapa expondo pessoas em tempo real; todo check-in é voluntário e pode ser feito de forma anônima.

## 📈 Pensado para escalar

O Point está sendo **arquitetado e desenvolvido desde o primeiro commit com foco em escalabilidade, concorrência e estabilidade**, preparado para suportar no futuro **dezenas de milhares de usuários simultâneos**. 💪

| Decisão arquitetural | Impacto em escala e estabilidade |
|---|---|
| 🧩 **Backend modular por domínio** | Evolução independente de autenticação, descoberta, check-in, chat, agenda e painel B2B |
| 🪶 **API REST stateless com JWT (HS256)** | Escalabilidade horizontal direta entre múltiplas instâncias |
| 📄 **Paginação segura e cursor no chat** | Latência previsível mesmo com alto volume de histórico e proteção contra offsets extremos |
| ⚡ **Índices compostos e consultas em lote** | Eliminação de gargalos e prevenção de consultas N+1 |
| 🛡️ **Constraints e upserts atômicos no Postgres** | Integridade sob requisições simultâneas (check-ins, horários e exceções) |
| 🧪 **403 testes automatizados** | **264 no backend** (unitários, `@WebMvcTest` e integração com PostgreSQL real via Testcontainers) + **139 no frontend** (Vitest + Testing Library) |
| 🐘 **PostgreSQL padrão com Flyway** | Versionamento determinístico do schema e portabilidade entre provedores |

> 🔭 **Evoluções previstas para alta demanda:** testes de carga automatizados, cache do status aberto/fechado com ordenação no banco e busca tolerante a acentos (`unaccent` + `pg_trgm`).

## 🛠️ Stack técnica

| Camada | Tecnologias |
|---|---|
| ☕ **Backend** | Java 21, Spring Boot 3.5, Spring Security + JWT, Spring Data JPA, Flyway, Maven |
| 🐘 **Banco de dados** | PostgreSQL 17 (Supabase em produção, Docker em desenvolvimento) |
| ⚛️ **Frontend** | React 19, TypeScript, Vite, Tailwind CSS 4, Framer Motion, React Router, Lucide |
| 🧪 **Qualidade e Testes** | JUnit 5, Spring Security Test, Testcontainers, Vitest, React Testing Library |
| 📱 **Plataforma** | Web mobile-first preparado para PWA |

```text
point/
├── backend/            # ☕ API Spring Boot modular (com.point.api.<módulo>)
├── frontend/           # ⚛️ Aplicação web React + TypeScript
└── docker-compose.yml  # 🐘 PostgreSQL 17 local
```

## 🚀 Como rodar o projeto

### ✅ Pré-requisitos

- ☕ Java 21
- 🟢 Node.js 22.22.2+ ou 24.15+
- 🐳 Docker

### ▶️ Passo a passo

Execute cada serviço em um terminal a partir da raiz do repositório:

```bash
# 1. 🐘 Subir o banco de dados local (localhost:5432)
docker compose up -d

# 2. ☕ Subir a API (localhost:8080) — o Flyway aplica as migrations no boot
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=local

# 3. ⚛️ Subir o frontend (localhost:5173) — proxy /api -> :8080
cd frontend && npm install && npm run dev
```

### 🌴 Dados de demonstração

O profile `local` popula automaticamente um cenário fictício em **Guarapari - ES** com estabelecimentos, eventos, check-ins e conversas no chat.

| Perfil | E-mail | Senha |
|---|---|---|
| 🙋 Usuário | `ana@point.local` | `point-local-123` |
| 🏪 Dono de estabelecimento | `dono@point.local` | `point-local-123` |

> ⚠️ Essas contas existem exclusivamente no ambiente local (`profile=local`).

### 🧪 Testes e build

```bash
# Backend — 264 testes (integração exige Docker ativo)
cd backend && ./mvnw test

# Frontend — typecheck, 139 testes e build de produção
cd frontend && npm run typecheck && npm test && npm run build
```

## ⚙️ Configuração para nuvem (Supabase)

Use o [.env.example](.env.example) como referência para as variáveis de ambiente:

| Variável | Descrição |
|---|---|
| `POINT_DB_URL` / `POINT_DB_USER` / `POINT_DB_PASSWORD` | 🐘 Credenciais e string de conexão do PostgreSQL |
| `POINT_JWT_SECRET` | 🔑 Segredo criptográfico aleatório (32 bytes ou mais) |
| `POINT_JWT_TTL` | ⏳ Tempo de expiração do JWT (padrão `24h`) |
| `POINT_CORS_ORIGINS` | 🌐 Origens permitidas no CORS |
| `VITE_API_URL` | 🔗 URL base da API para o frontend (vazio em desenvolvimento) |

- 🔌 No Supabase, utilize a **conexão direta** ou o **Session pooler**.
- 🗃️ As migrations residem em `backend/src/main/resources/db/migration/` e rodam automaticamente na inicialização.
- 🔒 Todas as tabelas utilizam **RLS habilitado sem políticas públicas**: a Data API do Supabase fica bloqueada e somente o backend acessa os dados.

## 📚 Regras de negócio em destaque

- 🕒 **Aberto ou fechado** é sempre calculado no servidor respeitando o fuso IANA de cada estabelecimento, com exceções de data prevalecendo sobre a grade semanal.
- 🌙 **Noite operacional com corte às 06:00:** um check-in ou mensagem enviada às 01:30 de sábado pertence à noite de sexta, mantendo a continuidade do rolê sem resetar à meia-noite.
- 💬 **Chat sincronizado ao funcionamento:** o envio fecha junto com o estabelecimento, preservando o histórico para leitura e moderação (`is_deleted`, sem exclusão física).

## 📄 Direitos autorais

Este repositório contém **código proprietário** desenvolvido sob contrato pela **CayOS** e está público exclusivamente para fins de portfólio e demonstração técnica. Todos os direitos reservados — não é permitida cópia, redistribuição ou uso comercial sem autorização prévia.

---

<div align="center">

Desenvolvido com 🧡 pela **CayOS**

</div>