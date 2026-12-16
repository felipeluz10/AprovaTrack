# Atividades e sessões de estudo

## Conceitos
- Plano aprovado: proposta versionada de distribuição semanal.
- Atividade: unidade executável criada a partir de um item do plano aprovado.
- Sessão: ocorrência real de estudo; uma atividade pode ter várias sessões.
- Segmento: intervalo contínuo de tempo ativo dentro de uma sessão. Pausas encerram o segmento e retomadas abrem outro.

## Endpoints
- `POST /api/study-plans/{planId}/activities`: cria atividades dos itens do plano aprovado. Operação idempotente.
- `GET /api/activities?planId=&status=`: lista atividades, opcionalmente filtradas.
- `GET /api/activities/{id}`: detalhe e tempo ativo acumulado.
- `GET /api/activities/{id}/current-session`: recupera a sessão RUNNING/PAUSED da atividade, ou null.
- `PUT /api/activities/{id}/status`: altera status para PENDING, PLANNED, PARTIAL, POSTPONED, CANCELED ou COMPLETED.
- `POST /api/activities/{id}/sessions`: inicia nova sessão.
- `GET /api/study-sessions/{id}`: consulta sessão e duração ativa.
- `POST /api/study-sessions/{id}/pause`: pausa sessão em execução.
- `POST /api/study-sessions/{id}/resume`: retoma sessão pausada.
- `POST /api/study-sessions/{id}/finish`: encerra sessão.

## Regras de contabilização
Os timestamps são gerados pelo servidor. Cada início/retomada cria um segmento. Pausar/encerrar fecha o segmento aberto. O tempo ativo é a soma dos segmentos, sem incluir pausas ou períodos em que o navegador esteve fechado. Um índice único no PostgreSQL impede duas sessões RUNNING para o mesmo usuário.

A criação de atividades só aceita planos APPROVED e usa uma restrição única por item do plano para impedir duplicidade. Alterações posteriores no plano não modificam atividades criadas. Tempo ativo não implica conclusão nem domínio do conteúdo.


## Recuperação de sessão interrompida

Enquanto uma sessão está em execução, o frontend envia um heartbeat autenticado a cada 30 segundos para `POST /api/study-sessions/{id}/heartbeat`. O backend considera a sessão interrompida quando não recebe heartbeat por mais de 90 segundos: fecha o segmento no horário do último heartbeat e muda a sessão para `PAUSED`. Ao retornar, o estudante pode retomar explicitamente a sessão. Assim, períodos sem confirmação do cliente não são contabilizados. O heartbeat é baseado no relógio do servidor; falhas de rede podem fazer o último intervalo de até 90 segundos não ser creditado integralmente.
