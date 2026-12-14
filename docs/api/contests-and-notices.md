# Concursos e editais — API MVP

Todas as rotas exigem sessão autenticada e respeitam a propriedade do usuário.

## Concursos
- `GET/POST /api/contests` — lista e cadastro. Lista aceita `includeArchived=true`.
- `GET/PUT /api/contests/{id}` — consulta e atualização.
- `PUT /api/contests/{id}/primary` — define o concurso principal.
- `POST /api/contests/{id}/archive|reactivate` — arquivamento e reativação.

A prioridade estratégica (1 a 5) é independente da situação administrativa. Um índice único parcial assegura no máximo um concurso principal ativo por usuário.

## Editais e versões
- `GET/POST /api/contests/{id}/notices` — consulta e cadastro de edital.
- `GET/POST /api/notices/{id}/versions` — lista e cria uma nova versão em estado DRAFT.
- `GET/POST /api/notice-versions/{id}/items` — lista e inclui itens no snapshot.
- `PUT/DELETE /api/notice-versions/{versionId}/items/{itemId}` — altera ou remove item somente enquanto a versão está em DRAFT.
- `POST /api/notice-versions/{id}/publish` — publica e congela a versão.
- `GET /api/notice-versions/compare?before={uuid}&after={uuid}` — compara duas versões publicadas do mesmo edital.

Itens aceitam `parentItemId`, `stableKey`, `itemType` (DISCIPLINE, SECTION, TOPIC, SUBTOPIC, OTHER), `originalText`, `weight` e `sequenceOrder`. A chave estável permite reconhecer o mesmo item entre versões; itens sem chave são tratados como removidos/adicionados na comparação.

O cadastro é manual. Importação de PDF, extração por IA e associação com conteúdos da biblioteca pertencem a incrementos posteriores.
