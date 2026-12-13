# Backend — AprovaTrack API

API REST do AprovaTrack, implementada em Java 25 e Spring Boot 4.2.0.

## Pré-requisitos

- JDK 25
- Apache Maven 3.10.3 (Maven Wrapper será incluído/validado na etapa de toolchain)
- Docker Compose para os serviços locais

## Executar

Na pasta `backend/`:

```bash
mvn spring-boot:run
```

## Testar

```bash
mvn test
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

## Estado atual

Scaffold inicial criado: configuração Maven, classe de inicialização Spring Boot, configuração Actuator e teste de contexto. O build e os testes ainda precisam ser executados no ambiente de desenvolvimento/CI; não considerar o scaffold validado até essa execução.
