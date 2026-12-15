export function formatDuration(seconds) {
  const value = Math.max(0, Math.floor(seconds));
  return [Math.floor(value / 3600), Math.floor((value % 3600) / 60), value % 60]
    .map(part => String(part).padStart(2, '0')).join(':');
}

export function elapsedSeconds(session, snapshotMs, nowMs) {
  return session.activeSeconds + (session.status === 'RUNNING'
    ? Math.max(0, Math.floor((nowMs - snapshotMs) / 1000)) : 0);
}

export function filterActivities(activities, status) {
  return activities.filter(activity => status === 'ACTIVE'
    ? !['COMPLETED', 'CANCELED'].includes(activity.status)
    : activity.status === status);
}

export function questionResultPayload(questionCount, correctCount, source = '') {
  if (!Number.isInteger(questionCount) || questionCount < 1
      || !Number.isInteger(correctCount) || correctCount < 0 || correctCount > questionCount) {
    throw new RangeError('Quantidade de questões ou acertos inválida.');
  }
  return {
    questionCount,
    correctCount,
    incorrectCount: questionCount - correctCount,
    source: source.trim() || null,
  };
}

// The API exposes accuracy as a percentage in the range 0..100.
export function accuracyPercentage(accuracy) {
  return accuracy == null ? null : accuracy;
}
