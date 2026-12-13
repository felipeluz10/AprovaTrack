# Backend — AprovaTrack API

API REST do AprovaTrack, implementada em Java 25 e Spring Boot 4.2.0.

## Pré-requisitos

- JDK 25
- Apache Maven 3.10.3 (Maven Wrapper ainda será adicionado e validado)
- Docker com Docker Compose

## Iniciar o banco

Na raiz do repositório:

```bash
docker compose -f infrastructure/compose.yaml up -d postgres
```

## Executar a API

Na pasta `backend/`:

```bash
mvn spring-boot:run
```

A API usa por padrão `jdbc:postgresql://localhost:5432/aprovatrack`, usuário `aprovatrack` e senha local `aprovatrack_dev`. Esses valores podem ser substituídos por `DB_URL`, `DB_USERNAME` e `DB_PASSWORD`.

## Testar

```bash
mvn verify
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

Scaffold inicial criado: configuração Maven, classe de inicialização Spring Boot, Actuator, integração de datasource, JPA, Flyway e teste de contexto. O build e os testes ainda precisam ser executados no ambiente de desenvolvimento/CI; não considerar o scaffold validado até essa execução.
