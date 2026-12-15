# AprovaTrack

Plataforma pessoal para transformar editais e objetivos de concursos em planos de estudo executáveis, acompanhar a execução e adaptar revisões com base em evidências de aprendizagem. O foco inicial são concursos de Tecnologia da Informação.

## Estado atual

O MVP já possui uma API funcional e um primeiro frontend navegável.

### Backend implementado
- Identidade, bootstrap do primeiro usuário, login por sessão HTTP e proteção CSRF.
- Biblioteca de categorias, disciplinas, conteúdos reutilizáveis, hierarquia, pré-requisitos e materiais.
- Concursos, editais versionados, mapeamentos de conteúdo e cobertura ponderada.
- Perfil profissional, disponibilidade e metas de estudo.
- Planejamento semanal versionado, aprovação e replanejamento.
- Atividades, sessões com tempo ativo, evidências de aprendizagem e resultados de questões.
- Revisões adaptativas, flashcards e dashboard de execução/aprendizagem.

### Frontend implementado
- Vue 3, TypeScript, Vite, Vue Router e Pinia.
- Login e recuperação de sessão.
- Dashboard inicial conectado à API.
- Frontend: objetivos profissionais e disponibilidade, concursos/editais versionados e mapeados, biblioteca de conteúdos, metas com progresso, planejamento semanal, execução de atividades, revisões adaptativas e flashcards com repetição espaçada.

## Stack

- Java 25, Spring Boot 4.2 e Maven.
- PostgreSQL 18 e Flyway.
- Vue 3, TypeScript, Vite, Vue Router e Pinia.
- Testes backend com JUnit e PostgreSQL Testcontainers.
- CI separado para backend e frontend.

Arquitetura: monólito modular. A API é a autoridade das regras de negócio e autorização; o frontend não deve duplicar essas regras.

## Executar localmente

### 1. Banco de dados

Na raiz do repositório:

```bash
cp .env.example .env
docker compose -f infrastructure/compose.yaml up -d postgres
```

Os valores padrão são destinados somente ao desenvolvimento local. Consulte [infraestrutura](infrastructure/README.md).

### 2. Backend

Configure um token forte para o bootstrap inicial e inicie a API:

```bash
export BOOTSTRAP_TOKEN="$(openssl rand -hex 32)"
./mvnw -f backend/pom.xml spring-boot:run
```

A API fica em `http://localhost:8080`; saúde em `/actuator/health`.

O primeiro usuário é criado uma única vez por `POST /api/auth/bootstrap`, com `token`, `email`, `displayName` e `password`. Use o mesmo valor de `BOOTSTRAP_TOKEN` configurado no backend. Depois, autentique-se pelo frontend.

### 3. Frontend

Em outro terminal:

```bash
cd frontend
npm install
npm run dev
```

Abra `http://localhost:5173`. O servidor Vite encaminha `/api` para o backend local.

### 4. Testes

```bash
./mvnw -f backend/pom.xml verify
cd frontend
npm install
npm test
npm run build
```

Os workflows [Backend CI](.github/workflows/backend-ci.yml) e [Frontend CI](.github/workflows/frontend-ci.yml) validam as respectivas aplicações.

## Documentação

- [Índice da documentação](docs/README.md)
- [Escopo do produto](docs/requirements/product-scope.md)
- [Backlog do MVP](docs/requirements/mvp-backlog.md)
- [Arquitetura](docs/architecture/architecture.md)
- [Modelo de domínio](docs/domain/domain-model.md)
- [Instruções para agentes de código](AGENTS.md)

## Princípios do produto

- O usuário mantém controle sobre alterações relevantes no planejamento.
- Cobertura do edital, domínio, desempenho, progresso do material e tempo estudado são métricas distintas.
- Histórico de planos, atividades e tentativas deve ser preservado.
- Ausência de evidência não significa domínio nem falta de conhecimento.
- Revisões são adaptativas, explicáveis e ajustáveis.
- Implementar jornadas verticais, com testes de integração e ownership em todas as operações.
