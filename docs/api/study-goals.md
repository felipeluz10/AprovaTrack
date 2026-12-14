# Metas de estudo — API MVP

- `GET /api/study-goals` — lista com filtros opcionais `status`, `contestId`, `disciplineId` e `contentId`.
- `POST /api/study-goals` — cria meta; aceita `parentGoalId` para criar submeta.
- `GET/PUT /api/study-goals/{id}` — consulta e atualiza.
- `POST /api/study-goals/{id}/archive` — arquiva sem apagar histórico.
- `GET /api/study-goals/{id}/children` — lista submetas.
- `GET/POST /api/study-goals/{id}/progress` — histórico e inclusão de medição.

Tipos e unidades: TIME/MINUTES, CONTENT/ITEMS, ACTIVITY/ACTIVITIES, PERFORMANCE/PERCENT. Períodos DAILY, WEEKLY e CUSTOM. Metas diárias cobrem uma data; metas semanais cobrem sete dias. O progresso de tempo, conteúdo e atividade é somado; para desempenho, é considerada a medição mais recente. O percentual pode superar 100% para metas quantitativas e é calculado como progresso/target.

O registro de progresso é append-only. Metas pausadas, concluídas ou canceladas não aceitam novas medições. A meta não é atividade ou sessão e o progresso de conteúdo não representa domínio.
