# Backend — AprovaTrack API

API REST do AprovaTrack, implementada em Java 25 e Spring Boot 4.2.0.

## Pré-requisitos

- JDK 25
- Docker Engine/Desktop com Docker Compose (necessário para testes de integração com Testcontainers)

Maven não precisa ser instalado globalmente: o repositório inclui Maven Wrapper 3.3.4, configurado para baixar e executar Maven 3.10.3.

## Iniciar o banco para desenvolvimento local

Na raiz do repositório:

```bash
cp .env.example .env
docker compose -f infrastructure/compose.yaml up -d postgres
```

O arquivo `.env` é local e ignorado pelo Git. Os valores padrão do Compose são apenas para desenvolvimento.

## Executar a API

Na raiz do repositório:

```bash
./mvnw -f backend/pom.xml spring-boot:run
```

No Windows:

```powershell
.\mvnw.cmd -f backend\pom.xml spring-boot:run
```

A API usa por padrão `jdbc:postgresql://localhost:5432/aprovatrack`, usuário `aprovatrack` e senha local `aprovatrack_dev`. Esses valores podem ser substituídos por `DB_URL`, `DB_USERNAME` e `DB_PASSWORD`.

## Testar

Os testes de integração iniciam PostgreSQL 18 automaticamente com Testcontainers. Docker deve estar disponível.

```bash
./mvnw -f backend/pom.xml verify
```

## Health checks

Com a aplicação em execução:

- `GET /actuator/health`
- `GET /actuator/health/liveness`
- `GET /actuator/health/readiness`

## Persistência

- Flyway controla todas as mudanças estruturais do banco.
- A migração inicial cria o schema `app`; migrações de funcionalidades serão adicionadas de forma incremental.
- Hibernate usa `ddl-auto=validate`; não cria nem atualiza o esquema automaticamente.
- O schema padrão de persistência é `app`.

## Convenções

- Manter o domínio independente de Spring, JPA e HTTP.
- Organizar código por módulo de negócio e camadas internas.
- Não expor entidades JPA diretamente pela API.
- Configurações sensíveis somente por variáveis de ambiente ou mecanismo seguro equivalente.

## Estado atual

Maven Wrapper, scaffold Spring Boot, integração PostgreSQL/Flyway, migração inicial do schema e teste de integração com PostgreSQL 18 estão versionados. O build e os testes serão considerados validados somente após execução bem-sucedida no CI.
