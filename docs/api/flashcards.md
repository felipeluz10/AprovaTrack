# Flashcards

## Endpoints
- `POST /api/flashcard-decks`, `GET /api/flashcard-decks`: criar/listar baralhos.
- `POST /api/flashcards`, `GET /api/flashcards`, `GET /api/flashcards/{id}`, `PUT /api/flashcards/{id}`: criar, consultar e editar cartões.
- `PUT /api/flashcards/{id}/decks/{deckId}`: associar cartão a baralho.
- `PUT /api/flashcards/{id}/contents/{contentId}`: associar cartão a conteúdo.
- `GET /api/flashcards?deckId=&contentId=&dueOnly=true`: filtrar cartões.
- `POST /api/flashcards/{id}/attempts`, `GET /api/flashcards/{id}/attempts`: registrar e consultar tentativas.

## Tipos e repetição inicial
Tipos: QUESTION_ANSWER, CLOZE, TRUE_FALSE e MULTIPLE_CHOICE. As tentativas são históricas e compartilhadas entre baralhos. Avaliações AGAIN/HARD/GOOD/EASY sugerem próxima data em 1/2/4/7 dias, respectivamente. Este agendamento é heurístico inicial, não FSRS. Confiança e duração são preservadas como evidências separadas.
