# Dashboard e indicadores

## Endpoint
- `GET /api/dashboard/overview?from=YYYY-MM-DD&to=YYYY-MM-DD&contestId=`

Retorna minutos planejados, segundos ativos, quantidade de atividades (total/concluídas/parciais/pendentes), questões respondidas/acertos/erros, percentual de acerto, revisões vencidas/próximas e instante de geração.

## Fórmulas e semântica
- Tempo planejado: soma da duração prevista das atividades com data no período.
- Tempo ativo: soma dos segmentos de sessão que se sobrepõem ao período, com corte nos limites de data; pausas não entram.
- Atividades pendentes: PENDING, PLANNED, IN_PROGRESS e POSTPONED.
- Percentual de acerto: acertos / questões respondidas × 100; sem questões, valor nulo.
- Revisões vencidas/próximas são contagens globais do usuário, não filtradas pelo concurso.
- Cobertura do edital, tempo, conclusão, desempenho e autoavaliação permanecem indicadores distintos.

O endpoint exige período explícito e aceita filtro opcional por concurso. Todas as consultas são limitadas ao owner autenticado.
