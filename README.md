# AprovaTrack

Sistema pessoal de organização e acompanhamento de estudos para concursos, com foco estratégico em carreiras de Tecnologia da Informação (TI).

## Objetivo

Transformar objetivos de estudo e editais em um planejamento executável, acompanhar a execução e utilizar os resultados para melhorar os próximos ciclos de estudo.

## Estado do projeto

O repositório está na fase de preparação técnica e documentação. A implementação funcional ainda não começou.

## Stack planejada

- Backend: Java 25 LTS e Spring Boot 4.2.x.
- Frontend: Vue 3, TypeScript e Vite.
- Banco de dados: PostgreSQL 18.
- Persistência: Spring Data JPA / Hibernate.
- Migrações: Flyway.
- Testes: JUnit, Mockito, Testcontainers, Vitest e Playwright.
- Ambiente local: Docker Compose.

As versões definitivas devem ser verificadas quanto à disponibilidade e compatibilidade antes da criação dos projetos executáveis.

## Arquitetura

Monólito modular, com módulos organizados por domínio e separação entre apresentação, aplicação, domínio e infraestrutura. Não adotar microsserviços no MVP.

## Estrutura

- `backend/`: aplicação Java/Spring Boot.
- `frontend/`: aplicação Vue/TypeScript.
- `infrastructure/`: Docker, scripts e configurações operacionais.
- `docs/`: requisitos, arquitetura, domínio e decisões técnicas.

## Documentação

Consulte [AGENTS.md](AGENTS.md) para as instruções de trabalho dos agentes de código e a pasta [docs/](docs/) para a documentação do produto.

## Princípios

- O usuário mantém controle sobre alterações relevantes no planejamento.
- Cobertura do edital, domínio do conteúdo, desempenho, progresso do material e tempo estudado são indicadores distintos.
- Histórico de estudo deve ser preservado.
- Ausência de avaliação não significa ausência de conhecimento.
- Regras de negócio devem ser testáveis e independentes de detalhes de infraestrutura.
- Implementar incrementalmente, entregando jornadas completas.
