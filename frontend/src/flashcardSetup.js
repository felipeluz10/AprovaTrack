export function flashcardAttemptPayload(values) {
  const { responseText = '', rating, confidence, durationSeconds } = values;
  if (!['AGAIN','HARD','GOOD','EASY'].includes(rating)
      || !Number.isInteger(confidence) || confidence < 1 || confidence > 5
      || !Number.isInteger(durationSeconds) || durationSeconds < 0) {
    throw new RangeError('Avaliação, confiança ou duração inválida.');
  }
  return { responseText: responseText.trim() || null, rating, confidence, durationSeconds };
}
