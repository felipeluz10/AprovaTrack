# Leitura de materiais — API

Todos os endpoints exigem autenticação e respeitam o proprietário do material.

- `GET/PUT /api/library/materials/{id}/reading-position?contentId={uuid}`: consulta e persiste página, locator e percentual; sem `contentId`, o estado é global.
- `POST /api/library/materials/{id}/reading-sessions?contentId={uuid}`: inicia uma sessão.
- `GET /api/library/materials/{id}/reading-sessions/current`: recupera sessão RUNNING/PAUSED.
- `GET /api/library/materials/{id}/reading-sessions`: histórico recente.
- `POST /api/library/materials/{id}/reading-sessions/{sessionId}/pause|resume|finish`: controla a sessão.
- `GET/POST /api/library/materials/{id}/annotations?contentId={uuid}`: lista/cria anotações.
- `PUT/DELETE /api/library/materials/{id}/annotations/{annotationId}`: edita ou arquiva logicamente uma anotação.

O tempo ativo é calculado no servidor pela soma dos segmentos de sessão; pausas não são contabilizadas. Posição e anotações podem ser globais ou contextuais ao conteúdo. O percentual de leitura é independente do progresso de domínio do conteúdo e do progresso geral já registrado no catálogo.
