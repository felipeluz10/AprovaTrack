# ADR-002 — Stack tecnológica inicial

- **Status:** Aceita como baseline; versões exatas sujeitas à validação antes do bootstrap.
- **Data:** 2026-12-13

## Contexto

O AprovaTrack será desenvolvido como monólito modular. A stack deve favorecer integridade de dados, testabilidade, manutenção de longo prazo e evolução incremental. O backend também será um projeto de aprendizado em engenharia de software com Java.

## Decisão

Adotar a seguinte stack inicial:

| Área | Tecnologia |
|---|---|
| Backend | Java 25 LTS |
| Framework backend | Spring Boot 4.2.x |
| Web/API | Spring MVC e REST |
| Segurança | Spring Security |
| Persistência | Spring Data JPA e Hibernate |
| Banco de dados | PostgreSQL 18 |
| Migrações | Flyway |
| Build backend | Maven |
| Frontend | Vue 3 e TypeScript |
| Build frontend | Vite |
| Estado frontend | Pinia |
| Componentes | PrimeVue |
| Testes backend | JUnit, Mockito e Testcontainers |
| Testes frontend | Vitest e Vue Test Utils |
| Testes ponta a ponta | Playwright |
| Ambiente local | Docker Compose |

## Justificativa

- Java e Spring Boot atendem ao domínio relacional e às necessidades de segurança, transações e testes.
- PostgreSQL oferece integridade referencial e recursos adequados às consultas do produto.
- Vue e TypeScript permitem construir uma interface interativa sem acoplar regras de negócio ao frontend.
- Maven, Flyway e Docker Compose oferecem processos reproduzíveis para build, migração e desenvolvimento local.

## Restrições e diretrizes

1. Confirmar disponibilidade e compatibilidade das versões exatas, plugins e dependências antes de gerar os projetos executáveis.
2. Não atualizar versões principais sem registrar uma nova decisão.
3. Não introduzir microsserviços, mensageria distribuída ou CQRS completo no MVP sem necessidade demonstrada.
4. Não utilizar MongoDB como banco principal.
5. Manter regras de negócio independentes de frameworks e detalhes de persistência.
6. Não expor entidades JPA diretamente nos contratos REST.

## Consequências

- O backend será implementado em Java.
- O projeto utilizará Spring Boot e Maven.
- A persistência principal será relacional.
- O frontend será uma aplicação Vue independente que consome a API REST.
- A stack poderá ser ajustada por nova ADR caso a validação técnica encontre incompatibilidade relevante.

## Validação pendente

Antes do primeiro build executável, verificar:
- versão estável e requisitos do Spring Boot escolhido;
- compatibilidade com Java 25;
- versões compatíveis do Maven, plugins e dependências;
- disponibilidade das imagens Docker do PostgreSQL;
- compatibilidade das ferramentas de teste.
