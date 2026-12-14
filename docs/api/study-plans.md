# Planejamento semanal — persistência e contrato MVP

## Conceitos
- **Plano**: proposta semanal versionada. Não é uma atividade nem uma sessão de estudo.
- **Item do plano**: bloco sugerido associado opcionalmente a uma meta, concurso e conteúdo.
- **Aprovação**: transforma a versão em snapshot imutável. Alterações futuras devem gerar outra versão.
- **Replanejamento**: cria nova versão com referência à anterior; nunca atualiza um snapshot aprovado.

## Persistência (V11)
`study_plan` guarda semana, versão, estado, reserva aplicada, capacidade semanal, minutos planejados, motivo da geração e vínculo com versão anterior.
`study_plan_item` guarda data, duração, tipo, pontuação, justificativa e nomes de referência como snapshot. As FKs compostas garantem que as referências pertençam ao mesmo usuário.

Estados: DRAFT, APPROVED e SUPERSEDED. Motivos: INITIAL e REPLAN. A semana sempre começa na segunda-feira e cobre sete dias. Blocos MVP têm entre 25 e 90 minutos.

## Contrato HTTP planejado
- `POST /api/study-plans/generate` — gera uma proposta DRAFT para uma semana (segunda-feira).
- `GET /api/study-plans?weekStart=YYYY-MM-DD` — lista versões da semana.
- `GET /api/study-plans/{id}` — consulta plano e itens.
- `PUT /api/study-plans/{id}/items/{itemId}` — ajusta data/duração/ordem enquanto DRAFT.
- `DELETE /api/study-plans/{id}/items/{itemId}` — remove item enquanto DRAFT.
- `POST /api/study-plans/{id}/approve` — aprova a versão.
- Nova geração da mesma semana cria nova versão e preserva a anterior.

## Regras da geração
1. Exigir configuração de disponibilidade e janelas válidas; não presumir horários quando não houver configuração.
2. Excluir dias de descanso e janelas PROHIBITED. Considerar PREFERRED e POSSIBLE.
3. Aplicar a reserva configurada (padrão 15%) à capacidade disponível e respeitar simultaneamente os limites diário e semanal.
4. Usar metas ativas como demanda; não converter cobertura do edital em domínio.
5. Priorizar concurso principal/prioridade estratégica, importância confirmada do edital e metas vigentes. Ausência de evidência de aprendizagem não pode ser tratada como domínio.
6. Explicar a pontuação em cada item. Dividir demandas em blocos sem exceder a capacidade.
7. Alterações só são permitidas em DRAFT. A aprovação congela a versão.

## Observação de entrega
Esta etapa cria a estrutura relacional e fixa o contrato. A geração, edição, aprovação, replanejamento e testes de integração serão implementados sobre esse esquema antes de encerrar a issue.
