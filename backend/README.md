# Backend — AprovaTrack API

API REST do AprovaTrack, implementada em Java 25 e Spring Boot 4.2.0.

## Pré-requisitos

- JDK 25
- Docker Engine/Desktop com Docker Compose (necessário para testes de integração com Testcontainers)

Maven não precisa ser instalado globalmente: o repositório inclui Maven Wrapper 3.3.4, configurado para baixar e executar Maven 3.10.3.

## Iniciar o banco para desenvolvimento local

Na raiz do repositório:

```bash
docker compose -f infrastructure/compose.yaml up -d postgres
```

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

## Convenções

- Manter o domínio independente de Spring, JPA e HTTP.
- Organizar código por módulo de negócio e camadas internas.
- Não expor entidades de persistência diretamente na API.
- Configurações sensíveis somente por variáveis de ambiente ou mecanismo seguro equivalente.
- Evolução do banco exclusivamente por migrações Flyway.
- Hibernate usa `ddl-auto=validate`; nunca deve criar ou atualizar o esquema automaticamente.

## Estado atual

Scaffold inicial, integração JPA/PostgreSQL/Flyway, Maven Wrapper e teste de integração PostgreSQL 18 adicionados. A execução real do build ainda depende do GitHub Actions ou do ambiente local com JDK 25 e Docker; só considerar validado após pipeline verde.
