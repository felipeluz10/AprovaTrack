# ADR-002 — Stack tecnológica inicial

- **Status:** Aceita; baseline de versões validada em 2026-12-13.
- **Data:** 2026-12-13
- **Escopo:** stack do MVP; versões de patch devem ser atualizadas de forma controlada.

## Contexto

O AprovaTrack será desenvolvido como monólito modular. A stack deve favorecer integridade de dados, testabilidade, manutenção de longo prazo e evolução incremental. O backend também será um projeto de aprendizado em engenharia de software com Java.

## Decisão

Adotar a seguinte stack inicial:

| Área | Tecnologia / baseline |
|---|---|
| Backend | Java 25 LTS |
| Framework backend | Spring Boot 4.2.0 (GA estável) |
| Web/API | Spring MVC e REST |
| Segurança | Spring Security gerenciado pelo BOM do Spring Boot |
| Persistência | Spring Data JPA e Hibernate gerenciados pelo BOM do Spring Boot |
| Banco de dados | PostgreSQL 18 (imagem Docker major tag `postgres:18`; fixar patch/digest no ambiente de produção) |
| Migrações | Spring Boot Starter Flyway 4.2.0 + Flyway PostgreSQL gerenciado pelo BOM |
| Build backend | Maven 3.10.3 via Maven Wrapper 3.3.4 |
| Frontend | Vue 3 e TypeScript |
| Build frontend | Vite |
| Estado frontend | Pinia |
| Componentes | PrimeVue |
| Testes backend | JUnit, Mockito e Testcontainers 2.0.5 (módulos JUnit Jupiter e PostgreSQL) |
| Testes frontend | Vitest e Vue Test Utils |
| Testes ponta a ponta | Playwright |
| Ambiente local | Docker Compose |

## Matriz de compatibilidade validada

| Verificação | Resultado |
|---|---|
| Java 25 | Release LTS; decisão mantida |
| Spring Boot 4.2.0 | Versão estável publicada; requisitos oficiais aceitam Java 17 até Java 27 |
| Java 25 + Spring Boot 4.2.0 | Compatível conforme faixa oficial do Spring Boot |
| Maven | Spring Boot 4.2.0 requer Maven 3.6.3 ou superior; Maven 3.10.3 excede o mínimo |
| PostgreSQL | PostgreSQL 18 é release oficial; usar a linha major 18 |
| Containers de teste | Testcontainers 2.0.5 gerenciado pelo BOM do Spring Boot; PostgreSQL 18 validado em integração |

A matriz foi comprovada por build real no GitHub Actions em 2026-12-13. O pipeline utilizou JDK 25, Maven Wrapper 3.3.4/Maven 3.10.3, Spring Boot 4.2.0, Flyway e Testcontainers 2.0.5, iniciando PostgreSQL 18.7 e executando os testes de integração com sucesso. Ferramentas frontend ainda serão validadas quando o frontend for inicializado.

## Justificativa

- Java 25 é uma versão LTS e tem horizonte de suporte maior que releases intermediárias.
- Spring Boot 4.2.0 é estável e suporta Java 25 oficialmente.
- O Maven 3.10.3 é a versão corrente indicada pelo projeto Apache Maven na data da validação e supera o mínimo exigido pelo Spring Boot.
- PostgreSQL oferece integridade referencial e recursos adequados às consultas do produto.
- Vue e TypeScript permitem construir uma interface interativa sem acoplar regras de negócio ao frontend.
- Maven Wrapper, Flyway e Docker Compose oferecem processos reproduzíveis para build, migração e desenvolvimento local.

## Restrições e diretrizes

1. Usar o BOM do Spring Boot para alinhar Spring Framework, Spring Security, Spring Data e demais dependências gerenciadas; evitar fixar versões individuais sem justificativa.
2. Incluir Maven Wrapper 3.3.4 e fixar Maven 3.10.3 no repositório.
3. Fixar versões de plugins Maven e dependências não gerenciadas pelo BOM.
4. Não usar versões snapshot ou release candidate no MVP.
5. Não atualizar versões principais sem registrar uma nova decisão.
6. Para ambientes reprodutivos, fixar versão patch e digest das imagens Docker; a tag major `postgres:18` é adequada para desenvolvimento local, não é pin imutável.
7. Não introduzir microsserviços, mensageria distribuída ou CQRS completo no MVP sem necessidade demonstrada.
8. Não utilizar MongoDB como banco principal.
9. Manter regras de negócio independentes de frameworks e detalhes de persistência.
10. Não expor entidades JPA diretamente nos contratos REST.

## Consequências

- O backend será implementado em Java 25 com Spring Boot 4.2.0.
- O projeto utilizará Maven 3.10.3 via Wrapper.
- A persistência principal será PostgreSQL 18.
- O frontend será uma aplicação Vue independente que consome a API REST.
- A compatibilidade restante será verificada por build automatizado, testes e CI antes de considerar o bootstrap concluído.

## Fontes oficiais consultadas

- [Spring Boot — versões estáveis](https://docs.spring.io/spring-boot/)
- [Spring Boot 4.2 — requisitos de sistema](https://docs.spring.io/spring-boot/system-requirements.html)
- [Oracle — Java SE Support Roadmap](https://www.oracle.com/java/technologies/java-se-support-roadmap.html)
- [Apache Maven — downloads e versão corrente](https://maven.apache.org/download.cgi)
- [Apache Maven Wrapper — documentação](https://maven.apache.org/tools/wrapper/)
- [Spring Boot — inicialização com Flyway](https://docs.spring.io/spring-boot/how-to/data-initialization.html)
- [Testcontainers — PostgreSQL](https://java.testcontainers.org/modules/databases/postgres/)
- [PostgreSQL 18 — anúncio oficial](https://www.postgresql.org/about/news/postgresql-18-released/)
