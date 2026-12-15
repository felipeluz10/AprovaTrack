# Revisões de estudo

## Endpoints
- `POST /api/reviews`: cria revisão inicial para conteúdo e data.
- `GET /api/reviews?from=&to=&status=`: lista revisões.
- `GET /api/reviews/{id}`: consulta revisão.
- `GET /api/reviews/{id}/attempts`: histórico de tentativas.
- `POST /api/reviews/{id}/complete`: registra avaliação e cria próxima revisão sugerida.
- `PUT /api/reviews/{id}/postpone`: altera data.
- `POST /api/reviews/{id}/cancel`: cancela revisão pendente.

## Regra adaptativa inicial
A avaliação de desempenho é registrada na escala de 1 a 5. Desempenho 1–2 sugere 1 dia; 3 mantém o intervalo (mínimo 2); 4 duplica; 5 triplica. O intervalo máximo é 45 dias. A próxima revisão preserva modalidade e conteúdo, mas é um novo registro, mantendo histórico. A sugestão é explicável e a data pode ser ajustada.

A interface de execução conclui revisões vinculadas a atividades usando os resultados agregados de questões e o tempo ativo da atividade. A conclusão explícita cria a próxima revisão; finalizar uma sessão ou uma atividade não conclui a revisão automaticamente.

A escala é um heurístico MVP, não FSRS e não uma previsão de retenção. Autoavaliação, desempenho objetivo e domínio continuam separados.


## Integração com planejamento
Revisões pendentes ou adiadas com vencimento até o fim da semana podem ser incluídas no plano como blocos de 25 minutos. O item do plano e a atividade materializada preservam o identificador da revisão. A execução da sessão, por si só, não conclui a revisão nem determina domínio; a avaliação continua registrada no endpoint de conclusão da revisão.
