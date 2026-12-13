# Backend — AprovaTrack API

API REST do AprovaTrack, implementada em Java 25 e Spring Boot 4.2.0.

## Pré-requisitos

- JDK 25
- Docker Engine/Desktop com Docker Compose

Maven não precisa ser instalado globalmente: use o Maven Wrapper 3.3.4, configurado para baixar Maven 3.10.3.

## Banco e execução

Na raiz do repositório:

```bash
cp .env.example .env
docker compose -f infrastructure/compose.yaml up -d postgres
./mvnw -f backend/pom.xml spring-boot:run
```

No Windows, use `mvnw.cmd`. A API usa DB_URL, DB_USERNAME e DB_PASSWORD para configurar o PostgreSQL.

## Autenticação inicial

Configure um segredo forte em BOOTSTRAP_TOKEN e inicie a API. Sem esse segredo, o endpoint de bootstrap não permite criar conta. A primeira conta é criada por POST /api/auth/bootstrap com token, email, displayName e password (mínimo de 12 caracteres). O endpoint só permite uma conta inicial. Remova o segredo do ambiente depois de criar a conta.

A API usa sessão HTTP. O cliente chama GET /api/auth/csrf e envia o token retornado no header X-CSRF-TOKEN nas requisições POST. Endpoints:

- POST /api/auth/bootstrap — criação única da conta inicial.
- POST /api/auth/login — autenticação.
- GET /api/auth/me — identidade da sessão atual.
- POST /api/auth/logout — encerramento da sessão.

O cookie é HttpOnly e SameSite=Lax. Em produção, HTTPS e SESSION_COOKIE_SECURE=true são obrigatórios. Não desabilite CSRF para facilitar integração com o frontend.

## Testes

```bash
./mvnw -f backend/pom.xml verify
```

Os testes de integração usam Testcontainers e iniciam PostgreSQL 18 automaticamente. Docker deve estar disponível.

## Health checks

- GET /actuator/health
- GET /actuator/health/liveness
- GET /actuator/health/readiness

## Persistência

Flyway controla alterações estruturais; Hibernate usa ddl-auto=validate. Arquivos binários não devem ser armazenados no banco.
