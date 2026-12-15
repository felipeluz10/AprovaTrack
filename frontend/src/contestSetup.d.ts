export function noticeMappingPayload(values: {
  contentId: string; requiredDepthId?: string; importanceWeight?: number | null; notes?: string;
}): {
  contentId: string; requiredDepthId: string | null; importanceWeight: number | null;
  status: 'CONFIRMED'; origin: 'MANUAL'; confidence: number; notes: string | null;
};
