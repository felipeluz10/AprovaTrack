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
| CT01 | Cadastro, autenticação e acesso seguro | PR #80 integra jornada Playwright: bootstrap, login, dashboard, cookie HttpOnly, reload/restauração, logout e novo login. PR #89 adiciona testes backend PostgreSQL para /me anônimo (401), CSRF ausente/inválido (403), bootstrap com token inválido sem criar usuário, senha incorreta (401), e-mail inválido (400), rotação do ID de sessão no login e logout protegido por CSRF com invalidação da sessão. Backend CI #52403786127 e Authentication browser journey #52403786150 passaram no commit `2ceb826c2cc85b9748102aa1303d4ea4e86ebd55`. O teste `AuthenticationSessionExpiryTests` exercita bootstrap + login HTTP real, mantém o cookie de sessão e comprova 401 em `/api/auth/me` após 65s de inatividade com timeout de 1m; Backend CI #52407291953 e P0 Browser E2E #52407291972 passaram no commit `abf339bce2de0cc9459ccb9a27ffe7847d3b2517`. Commit `aff00f6` acrescenta tentativa de login com senha incorreta na jornada Playwright; Frontend CI #52408086296, Backend CI #52408086321 e P0 Browser E2E #52408086347 passaram. Commit `05f4778` amplia testes cross-user para sessão atual/detalhe da sessão, evidências de aprendizagem, desempenho agregado e revisões. A primeira execução revelou expectativa incorreta no teste de desempenho agregado: o endpoint retorna 404 quando o conteúdo não pertence ao usuário. Commit `ba251db` corrige a expectativa para 404; Backend CI #189 (run `52409375581`), Frontend CI #82 (run `52409375625`) e P0 Browser E2E #60 (run `52409375677`) passaram. Commit `cf63853` acrescenta verificações cross-user para metas profissionais, janelas/exceções de disponibilidade, profundidades/objetivos/pré-requisitos e cobertura de edital/concurso; Backend CI # (run `52409798346`), Frontend CI (run `52409798365`) e P0 Browser E2E (run `52409798355`) passaram. Commit `060129e` amplia a cobertura para posição de leitura, sessões de leitura, histórico e anotações de materiais; Backend CI (run `52409981967`), Frontend CI (run `52409981922`) e P0 Browser E2E (run `52409981888`) passaram. A auditoria de todos os recursos P0 e jornadas negativas adicionais continua pendente. | Teste automatizado parcial | Ampliar a auditoria de isolamento para as relações P0 ainda não cobertas e acrescentar jornadas negativas no navegador. |
| CT02 | Biblioteca: categorias, disciplinas e hierarquia de conteúdos | Fluxo de integração cobre criação, associação, hierarquia, ciclo, arquivamento e reativação; PR #67 testa isolamento entre proprietários para categorias e conteúdos. | Teste automatizado parcial | Validar operações no frontend e ampliar isolamento para demais relações da biblioteca. |
| CT03 | Profundidades de aprendizagem por conteúdo | Integração cobre profundidades, objetivos e pré-requisitos, inclusive prevenção de ciclo. | Teste automatizado parcial | Cobrir edição/exclusão e diferenças entre níveis de profundidade. |
| CT04 | Cadastro de concurso e edital versionado | Há fluxo de integração para múltiplos concursos e editais/versões; PR #67 verifica que outro usuário não consegue consultar concurso alheio. | Teste automatizado parcial | Cobrir isolamento de editais/versões e preservação integral de versões anteriores. |
| CT05 | Mapeamento de itens do edital para conteúdos | Serviços de mapeamento e cobertura estão implementados. | Implementado — evidência pendente | Testar muitos-para-muitos, profundidade exigida, remoção, isolamento e cobertura sem dupla contagem. |
| CT06 | Objetivos, metas e disponibilidade | Fluxo de integração cobre cadastro/atualização de meta e planejamento baseado em disponibilidade; PR #67 verifica isolamento de metas entre usuários. | Teste automatizado parcial | Testar limites diários/semanais, descanso, exceções, concorrência e isolamento de disponibilidade. |
| CT07 | Gerar proposta de planejamento semanal | Teste backend gera planos e verifica versões, itens e integração com revisões. | Teste automatizado parcial | Validar distribuição completa, limites de disponibilidade e justificativas em cenários variados. |
| CT08 | Editar, aprovar e versionar planejamento | Testes cobrem edição/exclusão DRAFT, bloqueio de alteração APPROVED e preservação do histórico/replanejamento (PRs #52, #54, #55, #58). | Teste automatizado parcial | Testar concorrência de edição/aprovação e aceite funcional ponta a ponta. |
| CT09 | Criar e organizar atividades, subtarefas e blocos | Atividades são criadas a partir do plano e executadas por sessões. | Implementado — evidência pendente | Cobrir subtarefas e múltiplos blocos, transições e tempo planejado versus realizado. |
| CT10 | Iniciar, pausar, retomar e concluir sessões de estudo | Integração cobre iniciar, pausar, retomar, concluir e impedir sessão simultânea; isolamento de sessão por usuário (PR #59). | Teste automatizado parcial | Cobrir concorrência entre comandos e reconciliação do tempo em cenários de falha. |
| CT11 | Recuperar sessão interrompida sem contabilizar inatividade | Além das evidências anteriores (PRs #49, #60, #62, #63 e #65), PR #82 adiciona corrida heartbeat × recovery, validada em Backend CI #50515436379 e P0 Browser E2E #50515436429. PR #86 executa interrupção real do contexto do navegador, aguarda timeout e verifica sessão PAUSED, atividade IN_PROGRESS e downtime excluído; Backend CI #51178612682, Frontend CI #51178612687 e P0 Browser E2E #51178612931 passaram. | Teste automatizado parcial | Consolidar os testes no fluxo principal e ampliar concorrência sob carga/múltiplas sessões; não marcar Validado sem aceite ponta a ponta completo. |
| CT12 | Registrar questões e resultados agregados | Integração cobre validação de quantidades, agregação de questões/acertos/erros e acurácia. | Teste automatizado parcial | Cobrir datas, fontes, edição e associação a conteúdos/concursos. |
| CT13 | Registrar autoavaliação e evidências de aprendizagem | Integração cobre autoavaliação, evidências de questões e agregados por conteúdo. | Teste automatizado parcial | Cobrir vínculo com sessão e preservação do histórico em alterações subsequentes. |
| CT14 | Revisões básicas e atualização de progresso/domínio | Integração cobre criação/conclusão de revisão, tentativa, intervalo adaptativo e inclusão no planejamento. | Teste automatizado parcial | Cobrir limites de carga, reagendamento, falhas e histórico de domínio. |
| CT15 | Dashboard, cobertura de edital, horas e relatório semanal | Teste de integração cobre agregados de dashboard para atividade, tempo, questões e acurácia. | Teste automatizado parcial | Cobrir cobertura de edital e filtros por concurso/período, incluindo reconciliação com domínio. |
| CT16 | Reorganizar atividades pendentes sem perder concluídas/parciais nem alterar plano silenciosamente | PR #83 testa que nova proposta DRAFT não altera nem duplica atividades materializadas e preserva PARTIAL/COMPLETED (Backend CI #50563891867; P0 Browser E2E #50563891873). PR #84 reconcilia itens de planos aprovados por chave lógica, preservando IDs/status/histórico e evitando duplicação; Backend CI #50941338506 e P0 Browser E2E #50941338560 passaram. | Teste automatizado parcial | Ampliar casos de correspondência ambígua/múltiplos blocos e verificar histórico de sessões em todos os tipos de atividade. |
| CT17 | Backup, restauração e exportação básica com proteção dos dados | PR #87 no commit `783370617537170bc2a8327766f5f16114d8e188`: exportação JSON autenticada e isolada por proprietário, allowlist ampliada para metas profissionais e progresso de metas; integração PostgreSQL com dois usuários e relações de concurso/edital, disponibilidade e metas. Backend CI #52400242230, Infrastructure Scripts CI #52400242201 (inclui round-trip age/checksum/restore em PostgreSQL isolado) e P0 Browser E2E #52400242231 passaram. | Teste automatizado parcial | Revisar formato/escopo e recuperação/importação, se exigida; testar cópia rclone em destino remoto real, gestão/recuperação de chaves, monitoramento e runbook. |

## Verificações transversais

| Controle | Evidência | Estado |
|---|---|---|
| Migrações versionadas | Flyway aplicado no teste de integração com PostgreSQL 18. | Automatizado; cobertura de migrações a inventariar. |
| Backend CI | Maven verify com Testcontainers/PostgreSQL 18; PRs recentes executaram com sucesso. | Ativo; cobertura de domínio ainda incompleta. |
| Frontend CI | Vitest/Vue Test Utils, type-check e build de produção configurados; PRs #50/#51 passaram. | Ativo; falta teste integrado contra API real. |
| Isolamento por proprietário | PR #59 verifica acesso cruzado negado para planos, atividades e sessões; PR #67 amplia os testes para categorias, conteúdos, materiais, concursos, metas e flashcards (incluindo tentativas e filtro por deck). Backend CI run #50416637327: sucesso. | Automatizado parcial; ainda ampliar para editais/versões, mapeamentos, histórico de progresso, disponibilidade e demais relações P0. |
| Recuperação temporal | PRs #60, #62, #63 e #65 cobrem stale heartbeat, transição atômica, idempotência e pausa manual; PR #82 testa corrida heartbeat/recovery; PR #86 testa interrupção real no navegador. | Automatizado parcial; consolidar na branch principal e ampliar cenários de carga/múltiplas sessões. |
| Backup/restauração | PR #53 valida round-trip PostgreSQL; PR #87, commit `7833706`, valida round-trip com age, checksum, ausência do dump em claro e restauração descriptografada em banco isolado (Infrastructure Scripts CI #52400242201: sucesso). | Round-trip automatizado aprovado; destino remoto real, gestão de chave e monitoramento pendentes. |
| Backup externo, criptografia e monitoramento | Runbook descreve backup local e cron; destino remoto depende de configuração do ambiente. | Pendente operacional. |
| Autenticação frontend/API | PR #80 executa jornada de navegador com API real, cookie HttpOnly, reload, logout e novo login. PR #89 cobre respostas negativas, CSRF, rotação de sessão, invalidação no logout e expiração real após timeout de 1m; Backend CI #52407291953 e P0 Browser E2E #52407291972 passaram no commit `abf339bce2de0cc9459ccb9a27ffe7847d3b2517`. A jornada Playwright com senha incorreta passou em Frontend CI #52408086296, Backend CI #52408086321 e P0 Browser E2E #52408086347 no commit `aff00f6`. Issue #25 concluída em 19/12/2026. | Automatizado parcial; testes cross-user adicionais passaram no PR #89; ainda falta auditoria abrangente dos recursos P0 e ampliar cenários negativos no navegador. |

## Fora do P0

Gestão avançada de materiais, leitor PDF, rastreamento de posição, banco de questões completo, simulados, flashcards, exportações avançadas, IA, planejamento preditivo, integrações e PWA não ampliam o baseline de aceite P0.

## Resultado da auditoria

**P0 ainda não está validado.** Existem testes automatizados importantes, mas vários critérios permanecem parciais e ainda faltam testes integrados/operacionais.

Prioridades de fechamento:

1. Consolidar PRs #82 e #86 (CT11) e PRs #83 e #84 (CT16), após revisão e aceite.
2. Completar CT01 com autorização cross-user abrangente e cenários negativos no navegador; expiração real/timeout já tem teste HTTP automatizado aprovado.
3. Ampliar isolamento multiusuário para editais/versões, mapeamentos, histórico de progresso, disponibilidade e demais relações P0.
4. Revisar o contrato do JSON de exportação e definir formalmente se recuperação/importação faz parte do aceite; testar o fluxo se exigido pelo produto.
5. Configurar e testar destino remoto rclone real, gestão/recuperação de chaves e monitoramento do backup.
6. Executar testes de aceite ponta a ponta e registrar evidências por critério.

Nenhum critério deve ser marcado como **Validado** sem execução comprovada.
