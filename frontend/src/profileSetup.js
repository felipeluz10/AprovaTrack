export function availabilitySettingsPayload(values) {
  const { availabilityType, weeklyMaxMinutes, dailyTargetMinutes, dailyMaxMinutes, bufferPercent } = values;
  if (!['FIXED','FLEXIBLE','HYBRID'].includes(availabilityType)) throw new RangeError('Modelo de disponibilidade inválido.');
  for (const value of [weeklyMaxMinutes,dailyTargetMinutes,dailyMaxMinutes,bufferPercent]) {
    if (!Number.isInteger(value)) throw new RangeError('Informe limites em minutos inteiros.');
  }
  if (weeklyMaxMinutes < 0 || weeklyMaxMinutes > 10080 || dailyTargetMinutes < 0
      || dailyMaxMinutes < 0 || dailyMaxMinutes > 1440 || dailyTargetMinutes > dailyMaxMinutes
      || bufferPercent < 10 || bufferPercent > 20) throw new RangeError('Limites de disponibilidade inválidos.');
  return { availabilityType, weeklyMaxMinutes, dailyTargetMinutes, dailyMaxMinutes, bufferPercent };
}

export function availabilityWindowPayload(values) {
  const { dayOfWeek, startTime, endTime, preference } = values;
  if (!Number.isInteger(dayOfWeek) || dayOfWeek < 1 || dayOfWeek > 7
      || !/^([01]\\d|2[0-3]):[0-5]\\d$/.test(startTime)
      || !/^([01]\\d|2[0-3]):[0-5]\\d$/.test(endTime) || startTime >= endTime
      || !['PREFERRED','POSSIBLE','PROHIBITED'].includes(preference)) {
    throw new RangeError('Janela semanal inválida.');
  }
  return { dayOfWeek, startTime, endTime, preference };
}

export function availabilityExceptionPayload(values) {
  const { date, type, startTime = '', endTime = '', note = '' } = values;
  if (!/^\\d{4}-\\d{2}-\\d{2}$/.test(date) || !['UNAVAILABLE','ADDITIONAL'].includes(type)
      || Boolean(startTime) !== Boolean(endTime) || (startTime && (!/^([01]\\d|2[0-3]):[0-5]\\d$/.test(startTime)
        || !/^([01]\\d|2[0-3]):[0-5]\\d$/.test(endTime) || startTime >= endTime))
      || (type === 'ADDITIONAL' && !startTime)) {
    throw new RangeError('Exceção de disponibilidade inválida.');
  }
  return { date, type, startTime: startTime || null, endTime: endTime || null, note: note.trim() || null };
}
