# Matriz de aceite do P0 — AprovaTrack

**Baseline:** MVP aprovado em 12/12/2026  
**Regra de avaliação:** implementação aparente não equivale a aceite validado. Um critério só recebe **Validado** quando há evidência de teste executado que cubra o comportamento. CI de build, isoladamente, não valida fluxos de negócio.

## Legenda

- **Implementado — evidência pendente:** há código/fluxo identificável, mas falta teste de aceite suficiente.
- **Teste automatizado existente:** há teste relacionado no repositório; ainda é necessário confirmar cobertura integral do critério.
- **Pendente:** não foi encontrada evidência suficiente nesta auditoria.
- **Validado:** teste de aceite executado e aprovado, com evidência registrada.

## Critérios de aceite

| ID | Critério | Evidência inicial na main | Estado da auditoria | Próxima verificação |
|---|---|---|---|---|
| CT01 | Cadastro, autenticação e acesso seguro | `AuthController`, `LoginView.vue`, bootstrap de primeiro acesso e sessão HTTP | Implementado — evidência pendente | Testar bootstrap, login, logout, CSRF e isolamento entre usuários contra API real |
| CT02 | Biblioteca: categorias, disciplinas e hierarquia de conteúdos | Módulo de biblioteca e telas de conteúdos | Implementado — evidência pendente | Testar CRUD, hierarquia, ciclos, arquivamento e propriedade |
| CT03 | Profundidades de aprendizagem por conteúdo | Modelo e operações da biblioteca | Implementado — evidência pendente | Testar configuração independente da hierarquia e persistência |
| CT04 | Cadastro de concurso e edital versionado | Serviços e controllers de concursos/editais | Implementado — evidência pendente | Testar múltiplos concursos, versões e preservação da versão anterior |
| CT05 | Mapeamento de itens do edital para conteúdos | `NoticeMappingService` e `NoticeCoverageService` | Implementado — evidência pendente | Testar relações muitos-para-muitos, profundidade exigida e cobertura sem dupla contagem |
| CT06 | Objetivos, metas e disponibilidade | Serviços de objetivos/metas e configuração | Implementado — evidência pendente | Testar limites diários/semanais, descanso, exceções e persistência |
| CT07 | Gerar proposta de planejamento semanal | `StudyPlanService` e `PlanningView.vue` | Implementado — evidência pendente | Testar respeito à disponibilidade, prioridades e justificativas |
| CT08 | Editar, aprovar e versionar planejamento | Serviço/controller de planejamento e tela semanal | Implementado — evidência pendente | Testar aprovação explícita, histórico imutável e nova versão após edição |
| CT09 | Criar e organizar atividades, subtarefas e blocos | `StudyActivityService` e telas de execução/planejamento | Implementado — evidência pendente | Testar múltiplos blocos, estados e separação entre tempo planejado e realizado |
| CT10 | Iniciar, pausar, retomar e concluir sessões de estudo | `StudyActivityService` mantém sessões e segmentos ativos | Implementado — evidência pendente | Testar transições, concorrência, cálculo de tempo e persistência |
| CT11 | Recuperar sessão interrompida sem contabilizar inatividade | Sessões RUNNING/PAUSED consultáveis via serviço | Pendente de validação | Simular encerramento abrupto do navegador/servidor; confirmar recuperação segura e correção auditável |
| CT12 | Registrar questões e resultados agregados | Serviço de evidências e telas de avaliação | Implementado — evidência pendente | Testar consistência de quantidade/acertos/erros, data e associação a conteúdo |
| CT13 | Registrar autoavaliação e evidências de aprendizagem | `LearningEvidenceService` e fluxo de execução | Implementado — evidência pendente | Testar vínculo com conteúdo/sessão e preservação do histórico |
| CT14 | Revisões básicas e atualização de progresso/domínio | `StudyReviewService` e integração com evidências | Implementado — evidência pendente | Testar agendamento, conclusão, evidência e limites de carga |
| CT15 | Dashboard, cobertura de edital, horas e relatório semanal | `DashboardService`, `DashboardView.vue` e documentação da API | Implementado — evidência pendente | Testar agregações por período/concurso e distinção entre cobertura, domínio e desempenho |
| CT16 | Reorganizar atividades pendentes sem perder concluídas/parciais nem alterar plano silenciosamente | Fluxos de planejamento e atividades | Pendente de validação | Testar proposta de replanejamento, aprovação do usuário e preservação do histórico |
| CT17 | Backup, restauração e exportação básica com proteção dos dados | `infrastructure/backup.sh`, `restore.sh` e runbook operacional | Implementado — teste real pendente | Executar backup e restauração em banco isolado; validar integridade e exportação básica |

## Verificações transversais

| Controle | Evidência inicial | Estado |
|---|---|---|
| Migrações versionadas e execução em CI | Flyway e workflow backend | Pendente de auditoria de cobertura |
| Testes automatizados de backend | Existe teste de contexto; cobertura de domínio precisa ser inventariada | Pendente de auditoria |
| Testes automatizados de frontend | `npm test` executa testes Node nativos em `src/*.test.mjs`; não foi encontrada configuração Vitest/Vue Test Utils | Pendente frente ao critério técnico registrado na issue #25 |
| CI frontend | Workflow executa type-check/build; confirmar execução de testes no pipeline | Pendente de auditoria |
| CI backup/restore | Workflow Infrastructure Scripts CI executado com sucesso em 16/12/2026 | Teste de sintaxe/contrato aprovado; não substitui restauração real |
| Recuperação de sessão e consistência temporal | Sessões persistidas em segmentos; não há prova de recuperação abrupta nesta auditoria | Pendente |
| Proteção de dados e isolamento por proprietário | Há verificações de owner nos serviços inspecionados | Pendente de teste negativo/integração |
| Backup externo, criptografia e monitoramento | Runbook descreve execução local/cron; armazenamento remoto depende do ambiente | Pendente operacional |

## Fora do P0 (não antecipar)

O baseline de produto mantém gestão avançada de materiais, leitor PDF integrado, rastreamento de posição, banco de questões completo, simulados, flashcards, exportações avançadas, IA, planejamento preditivo, integrações e PWA para versões posteriores. As entregas de materiais/leitor já presentes no repositório não devem ampliar o escopo de aceite do P0.

## Resultado desta auditoria

**P0 ainda não está validado.** Há implementação identificável para grande parte da jornada, mas a auditoria não encontrou evidência suficiente para declarar os critérios aprovados. As prioridades de fechamento são:

1. Testes de integração dos fluxos críticos (autenticação/propriedade, planejamento/aprovação, atividade/sessão, evidências/dashboard).
2. Recuperação de sessões interrompidas e consistência de replanejamento.
3. Backup e restauração reais em ambiente isolado, além da exportação básica.
4. Inventário e execução dos testes frontend/backend em CI.
5. Atualização desta matriz com links para testes e resultados concretos.

Nenhum critério deve ser marcado como **Validado** sem execução comprovada.
