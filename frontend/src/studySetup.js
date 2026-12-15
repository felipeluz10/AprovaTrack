const GOAL_UNITS = { TIME: 'MINUTES', CONTENT: 'ITEMS', ACTIVITY: 'ACTIVITIES', PERFORMANCE: 'PERCENT' };

export function goalUnit(type) {
  const unit = GOAL_UNITS[type];
  if (!unit) throw new RangeError('Tipo de meta inválido.');
  return unit;
}

export function studyGoalPayload(values) {
  const { title, description = '', type, periodType, startDate, endDate, targetValue,
    parentGoalId = '', contestId = '', disciplineId = '', contentId = '' } = values;
  if (!title.trim() || title.trim().length > 180) throw new RangeError('Informe um título de até 180 caracteres.');
  const unit = goalUnit(type);
  if (!['DAILY', 'WEEKLY', 'CUSTOM'].includes(periodType)) throw new RangeError('Período inválido.');
  const start = Date.parse(startDate + 'T12:00:00Z');
  const end = Date.parse(endDate + 'T12:00:00Z');
  if (!Number.isFinite(start) || !Number.isFinite(end) || start > end) throw new RangeError('Período de datas inválido.');
  const days = Math.round((end - start) / 86_400_000);
  if (periodType === 'DAILY' && days !== 0) throw new RangeError('Meta diária deve usar uma única data.');
  if (periodType === 'WEEKLY' && days !== 6) throw new RangeError('Meta semanal deve cobrir sete dias.');
  if (!Number.isFinite(targetValue) || targetValue <= 0 || (type === 'PERFORMANCE' && targetValue > 100)) {
    throw new RangeError('Alvo inválido para o tipo de meta.');
  }
  return { parentGoalId: parentGoalId || null, contestId: contestId || null, disciplineId: disciplineId || null,
    contentId: contentId || null, title: title.trim(), description: description.trim() || null,
    type, periodType, startDate, endDate, targetValue, unit };
}
