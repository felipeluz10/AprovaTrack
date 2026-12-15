# Evidências de aprendizagem

## Princípios
Tempo estudado, conclusão de atividade, resultado objetivo de questões e autoavaliação são dimensões separadas. Percentual de acerto não é sinônimo de domínio. Registros são históricos e append-only.

## Endpoints
- `POST /api/activities/{id}/question-results`: registra quantidade, acertos, erros e origem.
- `POST /api/activities/{id}/self-assessments`: registra dificuldade, aproveitamento percebido, confiança (escala 1–5) e observações.
- `GET /api/activities/{id}/learning-evidence`: histórico e totais da atividade.
- `GET /api/learning-performance?contentId=&from=&to=`: indicadores agregados por conteúdo e período.

## Fórmulas
- Questões respondidas = soma de questionCount.
- Percentual de acerto = soma de correctCount / soma de questionCount × 100.
- Médias de dificuldade, aproveitamento percebido e confiança são calculadas separadamente.
- Sem questões respondidas, percentual de acerto é nulo.

Cada atividade precisa estar associada a um conteúdo para receber evidências. O servidor determina timestamps. O owner autenticado é aplicado em todas as operações.
