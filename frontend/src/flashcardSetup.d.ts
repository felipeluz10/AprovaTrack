export function flashcardAttemptPayload(values: {
  responseText?: string; rating: 'AGAIN' | 'HARD' | 'GOOD' | 'EASY'; confidence: number; durationSeconds: number;
}): { responseText: string | null; rating: string; confidence: number; durationSeconds: number };
