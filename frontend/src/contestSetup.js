export function noticeMappingPayload(values) {
  const { contentId, requiredDepthId = '', importanceWeight = null, notes = '' } = values;
  if (!contentId) throw new RangeError('Selecione um conteúdo da biblioteca.');
  if (importanceWeight != null && (!Number.isFinite(importanceWeight) || importanceWeight < 0)) {
    throw new RangeError('A importância não pode ser negativa.');
  }
  return { contentId, requiredDepthId: requiredDepthId || null, importanceWeight,
    status: 'CONFIRMED', origin: 'MANUAL', confidence: 1, notes: notes.trim() || null };
}
