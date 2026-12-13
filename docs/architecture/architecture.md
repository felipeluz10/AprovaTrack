# Arquitetura de Software

## Decisão principal

Adotar monólito modular com princípios de Clean Architecture/arquitetura hexagonal. Uma aplicação implantável e um banco relacional no MVP. Não adotar microsserviços, mensageria distribuída ou CQRS completo sem necessidade comprovada.

## Camadas

- Presentation: API REST, controllers, requests e responses.
- Application: casos de uso, orquestração, comandos e consultas.
- Domain: entidades, objetos de valor, invariantes e serviços de domínio.
- Infrastructure: persistência, integrações, armazenamento e adaptadores.

O domínio não depende de Spring, JPA, HTTP ou infraestrutura.

## Módulos

identity, professional, library, materials, contests, planning, activities, execution, learning, assessment, reviews, dashboard e notifications.

Os módulos comunicam-se por contratos explícitos, casos de uso e eventos de aplicação/domínio quando apropriado. Evitar acesso indiscriminado às tabelas e regras internas de outros módulos.

## Persistência

Banco relacional PostgreSQL. Spring Data JPA/Hibernate para persistência e Flyway para migrações. Preferir integridade referencial e relacionamentos explícitos. Não usar JSON como substituto de relações centrais.

Metadados de arquivos ficam no banco; arquivos binários ficam em armazenamento próprio.

## Histórico e versionamento

- Snapshots para versões de edital e planos aprovados.
- Histórico seletivo para mudanças de domínio, progresso, prioridade e estado.
- Auditoria para operações relevantes.
- Não versionar indiscriminadamente todas as entidades.

## Processamento assíncrono

Tarefas agendadas podem preparar notificações, revisões, resumos e backups. Devem ser idempotentes, rastreáveis e reexecutáveis. Tarefas automáticas não podem alterar silenciosamente planos aprovados.

## Sessões de estudo

Registrar intervalos ativos e pausas. O tempo efetivo deriva dos intervalos ativos. O servidor é a referência temporal. Períodos em que a aplicação esteve fechada ou a sessão não estava ativa não são contabilizados automaticamente. Prever recuperação e controle de sessões concorrentes.

## Segurança

Todo registro de negócio deve ser associado ao usuário. Consultas e associações validam propriedade. Proteger autenticação, sessões, senhas, backups e arquivos. Preparar isolamento multiusuário, embora o MVP seja de uso individual.

## Consultas e relatórios

Dashboard utiliza serviços de consulta/read models. Não implementar CQRS completo inicialmente. Otimizar consultas com evidência de necessidade.

## Testabilidade

- Unitários para regras de domínio.
- Integração para casos de uso e persistência.
- Testcontainers para testes com PostgreSQL.
- Testes de API e ponta a ponta para jornadas críticas.
- Cobrir invariantes, concorrência, idempotência, tempo e versionamento.

## Implantação inicial

Uma aplicação backend, uma aplicação frontend, PostgreSQL e armazenamento de arquivos. Docker Compose para desenvolvimento local. Ambientes separados para desenvolvimento, testes e produção.

## Stack aprovada

- Java 25 LTS.
- Spring Boot 4.2.x, sujeito à confirmação de disponibilidade/compatibilidade no início da implementação.
- Spring MVC, Spring Security, Spring Data JPA.
- PostgreSQL 18.
- Flyway.
- Vue 3, TypeScript, Vite, Pinia e PrimeVue.
- Maven, JUnit, Mockito, Testcontainers, Vitest e Playwright.
- Docker Compose.

## Pontos a resolver antes da implementação

1. Validar versões exatas e compatibilidade do conjunto de dependências.
2. Definir política de autenticação e recuperação de senha.
3. Fechar modelo físico e estratégia de integridade para associações.
4. Definir snapshots imutáveis de plano e edital.
5. Definir política de sessão ativa e recuperação do cronômetro.
6. Definir armazenamento e política de backup.
7. Definir convenções de transação e comunicação entre módulos.
