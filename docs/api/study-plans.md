# Planejamento semanal — API MVP

## Endpoints
- `POST /api/study-plans/generate` — gera proposta DRAFT. Corpo: `{"weekStart":"YYYY-MM-DD"}`; a data deve ser uma segunda-feira.
- `GET /api/study-plans?weekStart=YYYY-MM-DD` — lista versões da semana.
- `GET /api/study-plans/{id}` — consulta plano e itens.
- `PUT /api/study-plans/{id}/items/{itemId}` — altera data, duração e ordem de um item DRAFT.
- `DELETE /api/study-plans/{id}/items/{itemId}` — remove item de um DRAFT.
- `POST /api/study-plans/{id}/approve` — aprova o plano.
- `POST /api/study-plans/{id}/activities` — materializa atividades do plano aprovado.

## Geração
A geração usa metas ativas TIME, CONTENT e ACTIVITY vinculadas a conteúdos e vigentes na semana. Metas-pai com submetas ativas são omitidas para evitar duplicação de demanda. Metas de desempenho não geram blocos automaticamente. Para metas de conteúdo/atividade, cada unidade restante equivale a 50 minutos; metas de tempo usam os minutos restantes.

Revisões PENDING/POSTPONED com vencimento até o fim da semana também concorrem por capacidade, em blocos de 25 minutos. Revisões vencidas são posicionadas no primeiro dia da semana; as demais, na data de vencimento, se houver capacidade. A pontuação considera prioridade estratégica do concurso e importância confirmada do edital. O item e a atividade gerada mantêm o identificador da revisão original (`reviewId`).

Uma revisão presente em plano aprovado ou atividade executável não entra em outro plano. Revisões associadas apenas a versões DRAFT podem ser copiadas para uma nova versão DRAFT; os snapshots anteriores permanecem intactos. Assim, o usuário pode revisar a proposta antes de aprová-la, sem criar duas atividades executáveis.

## Disponibilidade
A disponibilidade considera janelas PREFERRED/POSSIBLE, ignora PROHIBITED, exclui dias de descanso, aplica exceções, respeita limites diário/semanal e desconta a reserva configurada. É necessário configurar limites e ao menos uma janela.

## Versionamento e integridade
Cada geração cria uma nova versão DRAFT. Somente DRAFT pode ser editado; aprovação congela itens e metadados. Ajustes validam novamente a capacidade. Plano, itens e revisões são isolados pelo usuário autenticado. Chaves estrangeiras compostas e índices únicos garantem integridade dos vínculos.
