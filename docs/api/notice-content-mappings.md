# Mapeamento de itens do edital para a biblioteca

Todas as rotas exigem autenticação. Cada mapeamento pertence a um item de uma versão específica do edital.

- `GET /api/notice-versions/{versionId}/mappings` — lista mapeamentos da versão.
- `GET /api/notice-versions/{versionId}/items/{itemId}/mappings` — lista mapeamentos de um item.
- `POST /api/notice-versions/{versionId}/items/{itemId}/mappings` — cria mapeamento.
- `PUT /api/notice-mappings/{id}` — altera mapeamento.
- `DELETE /api/notice-mappings/{id}` — remove somente a associação.
- `GET /api/contents/{contentId}/notice-mappings` — consulta editais atendidos por um conteúdo.

O corpo de criação/edição aceita `contentId`, `requiredDepthId` (opcional), `importanceWeight`, `status` (SUGGESTED, CONFIRMED, REJECTED), `origin` (MANUAL, SYSTEM), `confidence` entre 0 e 1 e `notes`. Mapeamentos manuais são confirmados por padrão; mapeamentos manuais não podem permanecer no estado SUGGESTED. A profundidade selecionada deve pertencer ao conteúdo escolhido.

O peso oficial permanece no item do edital. `importanceWeight` é a importância específica da relação item-conteúdo. Mapeamentos sugeridos não devem ser contabilizados como cobertura confirmada. A cobertura agregada ponderada será implementada separadamente.
