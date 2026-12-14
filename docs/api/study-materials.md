# Catálogo de materiais — API

Tipos aceitos: `BOOK`, `CHAPTER`, `HANDOUT`, `VIDEO`, `COURSE`, `ARTICLE`, `DOCUMENTATION`, `EXTERNAL_LINK`.

- `GET/POST /api/library/materials` — listagem paginada (filtros `q`, `type`) e cadastro.
- `GET/PUT /api/library/materials/{id}` — consulta e edição.
- `POST /api/library/materials/{id}/archive|reactivate` — arquivamento lógico.
- `GET /api/library/contents/{contentId}/materials` e `PUT/DELETE /api/library/contents/{contentId}/materials/{materialId}` — associação reutilizável.
- `GET /api/library/depths/{depthId}/materials` e `PUT/DELETE /api/library/depths/{depthId}/materials/{materialId}` — recomendação por profundidade.
- `GET/PUT /api/library/materials/{id}/progress` — progresso geral.
- `GET/PUT /api/library/contents/{contentId}/materials/{materialId}/progress` — progresso contextual do material para o conteúdo.

Corpos de associação aceitam `role` (`MAIN` ou `COMPLEMENTARY`), `sequenceOrder` e `recommendationNote`. Progresso aceita `status` (`NOT_STARTED`, `IN_PROGRESS`, `COMPLETED`) e `progressPercent` coerentes entre si.

A remoção de associação é lógica; o progresso contextual é mantido. O progresso do material nunca altera domínio/mastery do conteúdo. Upload, leitor de PDF e anotações em documentos permanecem fora do MVP.
