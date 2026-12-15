export interface StudySessionClock {
  status: 'RUNNING' | 'PAUSED' | 'COMPLETED';
  activeSeconds: number;
}
export interface StudyActivityStatus { status: string }
export function formatDuration(seconds: number): string;
export function elapsedSeconds(session: StudySessionClock, snapshotMs: number, nowMs: number): number;
export function filterActivities<T extends StudyActivityStatus>(activities: T[], status: string): T[];
export function questionResultPayload(questionCount: number, correctCount: number, source?: string): {
  questionCount: number; correctCount: number; incorrectCount: number; source: string | null;
};
export function accuracyPercentage(accuracy: number | null): number | null;
