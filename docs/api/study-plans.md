# Planejamento semanal — API MVP

## Endpoints
- `POST /api/study-plans/generate` — gera proposta DRAFT. Corpo: `{"weekStart":"YYYY-MM-DD"}`; a data deve ser uma segunda-feira.
- `GET /api/study-plans?weekStart=YYYY-MM-DD` — lista versões da semana.
- `GET /api/study-plans/{id}` — consulta plano e itens.
- `PUT /api/study-plans/{id}/items/{itemId}` — altera data, duração e ordem de um item DRAFT.
- `DELETE /api/study-plans/{id}/items/{itemId}` — remove item de um DRAFT.
- `POST /api/study-plans/{id}/approve` — aprova o plano.

## Geração
A geração usa metas ativas TIME, CONTENT e ACTIVITY vinculadas a conteúdos e vigentes na semana. Metas-pai com submetas ativas são omitidas para evitar duplicação de demanda. Metas de desempenho não geram blocos automaticamente. Para metas de conteúdo/atividade, cada unidade restante equivale, de forma explícita e revisável, a 50 minutos; metas de tempo usam os minutos restantes.

A ordenação usa prioridade estratégica do concurso e importância máxima dos mapeamentos CONFIRMED em versões publicadas do edital do concurso principal. O plano explica a pontuação de cada item. Cobertura de edital não é domínio; ausência de evidência não é tratada como domínio.

A disponibilidade considera janelas PREFERRED/POSSIBLE, ignora PROHIBITED, exclui dias de descanso, aplica exceções de indisponibilidade e intervalos adicionais, respeita limites diário/semanal e desconta a reserva configurada. É necessário configurar limites e ao menos uma janela. A semana é distribuída em blocos de 25 ou 50 minutos.

## Versionamento e integridade
Cada geração cria uma nova versão DRAFT. A versão anterior é preservada. Somente DRAFT pode ser editado; aprovação congela itens e metadados. Ajustes validam novamente a capacidade diária e semanal. Plano e itens são sempre isolados pelo usuário autenticado.

## Limitações MVP
A geração não cria atividades reais nem sessões de estudo. O horizonte é uma semana por chamada; a geração de várias semanas, algoritmo adaptativo avançado e integração com execução ficam para etapas posteriores.
