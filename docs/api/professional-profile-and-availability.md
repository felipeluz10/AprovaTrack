# Perfil profissional e disponibilidade

Todas as rotas exigem autenticação e operam apenas nos dados do usuário da sessão.

## Objetivos profissionais
- `GET/POST /api/profile/goals` — consultar e cadastrar objetivos.
- `PUT /api/profile/goals/{id}` — atualizar.
- `PUT /api/profile/goals/{id}/primary` — definir objetivo principal.
- `POST /api/profile/goals/{id}/archive` — arquivar preservando histórico.

Um objetivo ativo pode ser principal; objetivos podem ser secundários ou temporários por meio de prioridade, status e data-alvo.

## Disponibilidade
- `GET/PUT /api/profile/availability` — tipo FIXED, FLEXIBLE ou HYBRID, limite semanal, meta diária, limite diário e reserva.
- `GET/POST /api/profile/availability/windows` — janelas semanais (1=segunda a 7=domingo) com preferência PREFERRED, POSSIBLE ou PROHIBITED.
- `DELETE /api/profile/availability/windows/{id}` — remover janela.
- `GET/PUT /api/profile/availability/rest-days` — consultar e marcar/desmarcar dia de descanso.
- `GET/POST /api/profile/availability/exceptions` — indisponibilidade ou disponibilidade adicional por data.
- `DELETE /api/profile/availability/exceptions/{id}` — remover exceção.

A reserva padrão é 15% e pode variar entre 10% e 20%. Meta diária não pode exceder limite diário. Janelas semanais e exceções não podem se sobrepor; dias de descanso não aceitam janelas semanais. Uma exceção UNAVAILABLE sem horários representa o dia inteiro; ADDITIONAL exige início e fim.
