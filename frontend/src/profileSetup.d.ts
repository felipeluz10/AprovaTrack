export function availabilitySettingsPayload(values: {
  availabilityType: 'FIXED' | 'FLEXIBLE' | 'HYBRID'; weeklyMaxMinutes: number;
  dailyTargetMinutes: number; dailyMaxMinutes: number; bufferPercent: number;
}): {
  availabilityType: string; weeklyMaxMinutes: number; dailyTargetMinutes: number;
  dailyMaxMinutes: number; bufferPercent: number;
};
export function availabilityWindowPayload(values: {
  dayOfWeek: number; startTime: string; endTime: string; preference: 'PREFERRED' | 'POSSIBLE' | 'PROHIBITED';
}): { dayOfWeek: number; startTime: string; endTime: string; preference: string };
export function availabilityExceptionPayload(values: {
  date: string; type: 'UNAVAILABLE' | 'ADDITIONAL'; startTime?: string; endTime?: string; note?: string;
}): { date: string; type: string; startTime: string | null; endTime: string | null; note: string | null };
