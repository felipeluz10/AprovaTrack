export type StudyGoalType = 'TIME' | 'CONTENT' | 'ACTIVITY' | 'PERFORMANCE';
export type StudyGoalPeriod = 'DAILY' | 'WEEKLY' | 'CUSTOM';
export function goalUnit(type: StudyGoalType): 'MINUTES' | 'ITEMS' | 'ACTIVITIES' | 'PERCENT';
export function studyGoalPayload(values: {
  title: string; description?: string; type: StudyGoalType; periodType: StudyGoalPeriod;
  startDate: string; endDate: string; targetValue: number; parentGoalId?: string;
  contestId?: string; disciplineId?: string; contentId?: string;
}): {
  parentGoalId: string | null; contestId: string | null; disciplineId: string | null; contentId: string | null;
  title: string; description: string | null; type: StudyGoalType; periodType: StudyGoalPeriod;
  startDate: string; endDate: string; targetValue: number; unit: string;
};
