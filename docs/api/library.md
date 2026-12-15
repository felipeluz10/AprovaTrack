# Biblioteca de conhecimento — API

Todas as rotas exigem autenticação e verificam a propriedade do usuário.

## Categorias e disciplinas
- `GET/POST /api/library/categories`
- `PUT /api/library/categories/{id}`
- `POST /api/library/categories/{id}/archive`
- `GET/POST /api/library/disciplines`
- `PUT /api/library/disciplines/{id}`
- `POST /api/library/disciplines/{id}/archive`
- `PUT/DELETE /api/library/categories/{categoryId}/disciplines/{disciplineId}`
- `GET /api/library/categories/{categoryId}/disciplines`

## Conteúdos
- `GET /api/library/contents?page=&size=&q=`
- `POST /api/library/contents`
- `GET/PUT /api/library/contents/{id}`
- `POST /api/library/contents/{id}/archive`
- `POST /api/library/contents/{id}/reactivate`
- `GET /api/library/contents/{id}/parents` e `GET /api/library/contents/{id}/children`
- `PUT/DELETE /api/library/contents/{parentId}/children/{childId}`
- `GET /api/library/disciplines/{disciplineId}/contents`
- `PUT/DELETE /api/library/disciplines/{disciplineId}/contents/{contentId}`

Criar conteúdo gera níveis de profundidade padrão. Relações hierárquicas não podem formar ciclos. Conteúdos são reutilizáveis entre disciplinas e editais; arquivamento preserva histórico.
