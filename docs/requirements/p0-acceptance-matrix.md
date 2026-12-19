# Matriz de aceite do P0 — AprovaTrack

**Baseline:** MVP aprovado em 12/12/2026  
**Regra:** implementação aparente não equivale a aceite validado. Um critério só recebe **Validado** quando há evidência de teste de aceite que cubra o comportamento completo.

## Legenda

- **Implementado — evidência pendente:** código/fluxo identificado, mas falta teste de aceite suficiente.
- **Teste automatizado parcial:** há teste executado para parte do critério; ainda faltam cenários ou validação integrada.
- **Pendente:** não há evidência suficiente.
- **Validado:** teste de aceite executado e aprovado, com evidência registrada.

## Critérios de aceite

| ID | Critério | Evidência registrada | Estado | Próxima verificação |
|---|---|---|---|---|
| CT01 | Cadastro, autenticação e acesso seguro | Testes backend cobrem bootstrap, login, logout e isolamento de recursos por proprietário (PRs #50, #51, #59); jornada real no navegador cobre bootstrap, login, dashboard, cookie HttpOnly, restauração após reload, logout e novo login (PR #80; execução P0 Browser E2E #50425474564 concluída com sucesso em 19/12/2026). | Validado | Manter a jornada E2E como regressão obrigatória em alterações de autenticação. |
| CT02 | Biblioteca: categorias, disciplinas e hierarquia de conteúdos | Fluxo de integração cobre criação, associação, hierarquia, ciclo, arquivamento e reativação; PR #67 testa isolamento entre proprietários para categorias e conteúdos. | Teste automatizado parcial | Validar operações no frontend e ampliar isolamento para demais relações da biblioteca. |
| CT03 | Profundidades de aprendizagem por conteúdo | Integração cobre profundidades, objetivos e pré-requisitos, inclusive prevenção de ciclo. | Teste automatizado parcial | Cobrir edição/exclusão e diferenças entre níveis de profundidade. |
| CT04 | Cadastro de concurso e edital versionado | Há fluxo de integração para múltiplos concursos e editais/versões; PR #67 verifica que outro usuário não consegue consultar concurso alheio. | Teste automatizado parcial | Cobrir isolamento de editais/versões e preservação integral de versões anteriores. |
| CT05 | Mapeamento de itens do edital para conteúdos | Serviços de mapeamento e cobertura estão implementados. | Implementado — evidência pendente | Testar muitos-para-muitos, profundidade exigida, remoção, isolamento e cobertura sem dupla contagem. |
| CT06 | Objetivos, metas e disponibilidade | Fluxo de integração cobre cadastro/atualização de meta e planejamento baseado em disponibilidade; PR #67 verifica isolamento de metas entre usuários. | Teste automatizado parcial | Testar limites diários/semanais, descanso, exceções, concorrência e isolamento de disponibilidade. |
| CT07 | Gerar proposta de planejamento semanal | Teste backend gera planos e verifica versões, itens e integração com revisões. | Teste automatizado parcial | Validar distribuição completa, limites de disponibilidade e justificativas em cenários variados. |
| CT08 | Editar, aprovar e versionar planejamento | Testes cobrem edição/exclusão DRAFT, bloqueio de alteração APPROVED e preservação do histórico/replanejamento (PRs #52, #54, #55, #58). | Teste automatizado parcial | Testar concorrência de edição/aprovação e aceite funcional ponta a ponta. |
| CT09 | Criar e organizar atividades, subtarefas e blocos | Atividades são criadas a partir do plano e executadas por sessões. | Implementado — evidência pendente | Cobrir subtarefas e múltiplos blocos, transições e tempo planejado versus realizado. |
| CT10 | Iniciar, pausar, retomar e concluir sessões de estudo | Integração cobre iniciar, pausar, retomar, concluir e impedir sessão simultânea; isolamento de sessão por usuário (PR #59). | Teste automatizado parcial | Cobrir concorrência entre comandos e reconciliação do tempo em cenários de falha. |
| CT11 | Recuperar sessão interrompida sem contabilizar inatividade | PR #49 implementa heartbeat de 30s e timeout de 90s; PR #60 testa sessão stale, fechamento no último heartbeat, exclusão do downtime e idempotência; PR #62 torna recuperação/fechamento atômicos; PR #63 verifica preservação da pausa manual; PR #65 executa duas leituras GET concorrentes da mesma sessão stale e verifica respostas, estado PAUSED, tempo ativo e fechamento único do segmento (Backend CI run #50415543984: sucesso). | Teste automatizado parcial | Testar corrida real entre heartbeat e recovery, múltiplas sessões e interrupção real no navegador. |
| CT12 | Registrar questões e resultados agregados | Integração cobre validação de quantidades, agregação de questões/acertos/erros e acurácia. | Teste automatizado parcial | Cobrir datas, fontes, edição e associação a conteúdos/concursos. |
| CT13 | Registrar autoavaliação e evidências de aprendizagem | Integração cobre autoavaliação, evidências de questões e agregados por conteúdo. | Teste automatizado parcial | Cobrir vínculo com sessão e preservação do histórico em alterações subsequentes. |
| CT14 | Revisões básicas e atualização de progresso/domínio | Integração cobre criação/conclusão de revisão, tentativa, intervalo adaptativo e inclusão no planejamento. | Teste automatizado parcial | Cobrir limites de carga, reagendamento, falhas e histórico de domínio. |
| CT15 | Dashboard, cobertura de edital, horas e relatório semanal | Teste de integração cobre agregados de dashboard para atividade, tempo, questões e acurácia. | Teste automatizado parcial | Cobrir cobertura de edital e filtros por concurso/período, incluindo reconciliação com domínio. |
| CT16 | Reorganizar atividades pendentes sem perder concluídas/parciais nem alterar plano silenciosamente | Geração de nova versão preserva plano anterior e associa versão anterior; edição/aprovação é explícita. | Teste automatizado parcial | Testar especificamente pendências, atividades parciais/concluídas, proposta, aprovação e não alteração silenciosa. |
| CT17 | Backup, restauração e exportação básica com proteção dos dados | PR #47 adicionou dump customizado, checksum SHA-256, validação e restore com confirmação. PR #53 executou round-trip real em PostgreSQL 18 isolado e CI passou. | Teste automatizado parcial | Definir/implementar exportação básica solicitada no aceite; validar criptografia/armazenamento externo e procedimento operacional. |

## Verificações transversais

| Controle | Evidência | Estado |
|---|---|---|
| Migrações versionadas | Flyway aplicado no teste de integração com PostgreSQL 18. | Automatizado; cobertura de migrações a inventariar. |
| Backend CI | Maven verify com Testcontainers/PostgreSQL 18; PRs recentes executaram com sucesso. | Ativo; cobertura de domínio ainda incompleta. |
| Frontend CI | Vitest/Vue Test Utils, type-check e build de produção configurados; PRs #50/#51 passaram. | Ativo; falta teste integrado contra API real. |
| Isolamento por proprietário | PR #59 verifica acesso cruzado negado para planos, atividades e sessões; PR #67 amplia os testes para categorias, conteúdos, materiais, concursos, metas e flashcards (incluindo tentativas e filtro por deck). Backend CI run #50416637327: sucesso. | Automatizado parcial; ainda ampliar para editais/versões, mapeamentos, histórico de progresso, disponibilidade e demais relações P0. |
| Recuperação temporal | PRs #60 e #63 cobrem stale heartbeat, último instante ativo, idempotência e preservação da pausa manual; PR #62 implementa a transição atômica; PR #65 testa duas leituras concorrentes da mesma sessão stale. | Automatizado parcial; concorrência heartbeat/recovery e interrupção real no navegador pendentes. |
| Backup/restauração | PR #53 executa backup e restore efetivos em banco PostgreSQL 18 isolado. | Round-trip automatizado aprovado; política operacional pendente. |
| Backup externo, criptografia e monitoramento | Runbook descreve backup local e cron; destino remoto depende de configuração do ambiente. | Pendente operacional. |
| Autenticação frontend/API | PR #80 adicionou jornada Playwright contra frontend e API reais; execução #50425474564 concluída com sucesso. | Validado para a jornada de autenticação coberta; ampliar cenários somente se houver mudança de contrato. |

## Fora do P0

Gestão avançada de materiais, leitor PDF, rastreamento de posição, banco de questões completo, simulados, flashcards, exportações avançadas, IA, planejamento preditivo, integrações e PWA não ampliam o baseline de aceite P0.

## Resultado da auditoria

**P0 ainda não está validado.** Existem testes automatizados importantes, mas vários critérios permanecem parciais e ainda faltam testes integrados/operacionais.

Prioridades de fechamento:

1. Completar CT11 com corrida concorrente heartbeat/recovery e interrupção real no navegador.
2. Manter a jornada integrada de autenticação no CI e ampliar a cobertura conforme novos fluxos forem adicionados.
3. Completar CT16 com cenários explícitos de pendências e atividades parciais/concluídas.
4. Definir e entregar exportação básica do CT17.
5. Ampliar isolamento multiusuário para editais/versões, mapeamentos, histórico de progresso, disponibilidade e demais relações P0.
6. Executar testes de aceite ponta a ponta e registrar evidências por critério.

Nenhum critério deve ser marcado como **Validado** sem execução comprovada.
