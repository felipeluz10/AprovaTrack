# Instruções para agentes — AprovaTrack

## Contexto do produto

AprovaTrack é um sistema pessoal de organização e acompanhamento de estudos para concursos. O foco estratégico profissional é Tecnologia da Informação (TI), mas o usuário pode acompanhar concursos de outras áreas. O sistema transforma editais e objetivos em planos executáveis, acompanha sessões e resultados e utiliza evidências para sugerir melhorias.

O projeto está em preparação. Não presuma que funcionalidades já foram implementadas apenas porque aparecem nos documentos de requisitos.

## Stack aprovada

- Backend: Java 25 LTS, Spring Boot 4.2.x, Spring MVC, Spring Data JPA, Hibernate e Spring Security.
- Frontend: Vue 3, TypeScript, Vite, Vue Router, Pinia e PrimeVue.
- Banco: PostgreSQL 18.
- Migrações: Flyway.
- Build backend: Maven.
- Testes: JUnit, Mockito, Testcontainers, Vitest, Vue Test Utils e Playwright.
- Ambiente local: Docker Compose.

Antes de gerar projetos executáveis, confirme a disponibilidade das versões e a compatibilidade entre plugins, dependências e ferramentas. Não atualize versões principais por iniciativa própria sem registrar a decisão.

## Arquitetura

- Monólito modular; não criar microsserviços no MVP.
- Organizar o código por módulo de negócio (package by feature).
- Separar responsabilidades de apresentação, aplicação, domínio e infraestrutura.
- O domínio não deve depender de Spring MVC, JPA ou detalhes de infraestrutura.
- Controllers devem ser finos; regras de negócio ficam no domínio ou nos casos de uso.
- Usar contratos explícitos para comunicação entre módulos.
- Evitar abstrações, camadas, interfaces e bibliotecas sem necessidade demonstrável.
- Não criar módulos vazios antecipadamente.

## Módulos de negócio previstos

identity, professional, library, materials, contests, planning, activities, execution, learning, assessment, reviews, dashboard e notifications.

Criar cada módulo gradualmente, quando seu escopo entrar no desenvolvimento.

## Regras de domínio que não podem ser violadas

1. Conteúdos da biblioteca são reutilizáveis entre disciplinas, trilhas e concursos.
2. Hierarquia de conteúdo e profundidade de aprendizagem são conceitos diferentes.
3. Evitar ciclos nas hierarquias e dependências.
4. Cobertura do edital não é sinônimo de domínio, desempenho, progresso de material ou tempo estudado.
5. Ausência de avaliação deve ser representada como não avaliada, nunca como domínio zero.
6. Conclusão de leitura ou atividade não implica automaticamente domínio do conteúdo.
7. Histórico de sessões, tentativas, avaliações e versões aprovadas deve ser preservado.
8. Atividades, blocos de planejamento e sessões de estudo são entidades distintas.
9. Tempo de estudo deve considerar apenas intervalos efetivamente ativos.
10. Alterações relevantes em planos aprovados exigem controle, histórico e aprovação do usuário.
11. O mesmo conteúdo pode ser associado a múltiplos itens de edital; requisitos de profundidade e peso pertencem ao contexto do edital.
12. Toda consulta e associação de dados deve respeitar a propriedade do usuário, preparando o domínio para futuro suporte multiusuário.

## Persistência e integridade

- Preferir banco relacional e chaves estrangeiras.
- Não usar JSON para substituir relacionamentos centrais.
- Evitar associações polimórficas sem estratégia explícita de integridade referencial.
- Usar Flyway para mudanças de esquema.
- Não expor entidades JPA diretamente pela API.
- Planejar transações e concorrência nos casos de uso.
- Snapshots de edital e de planejamento aprovado não podem ser alterados retroativamente por mudanças posteriores.

## Processo de trabalho

1. Antes de alterar código, inspecione a estrutura e os arquivos existentes.
2. Consulte a documentação relevante em `docs/`.
3. Implemente uma fatia pequena e coerente.
4. Adicione ou atualize testes.
5. Execute os testes e informe claramente o resultado; nunca afirme que testes passaram sem executá-los.
6. Atualize a documentação quando uma decisão ou comportamento mudar.
7. Evite mudanças não relacionadas à tarefa.
8. Não sobrescreva trabalho existente.
9. Não adicione segredos, credenciais, dados pessoais ou arquivos locais ao Git.
10. Ao encontrar ambiguidade de requisito, explicite a hipótese e prefira a solução reversível de menor escopo.

## Documentação

- Requisitos: `docs/requirements/`
- Arquitetura: `docs/architecture/`
- Domínio: `docs/domain/`
- Decisões arquiteturais: `docs/decisions/`

Documentos existentes são uma linha de base evolutiva. Ao identificar contradições, registre-as e proponha reconciliação; não altere silenciosamente decisões de produto.

## Escopo

MVP: biblioteca de conhecimento básica, concursos e editais, metas, planejamento, atividades, sessões, avaliações básicas e indicadores essenciais.

Versão 1.1: gestão avançada de materiais, banco de questões, simulados, flashcards, revisões completas e relatórios avançados.

Versão 2.0: IA, planejamento adaptativo avançado, previsões, PWA/offline e integrações.

Não antecipar funcionalidades posteriores sem justificativa explícita.
