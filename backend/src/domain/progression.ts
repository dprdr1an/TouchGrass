/**
 * Levels (decision D3, 2026-12-04): everyone starts at Level 1 and levels up every 1,000 XP.
 * Total XP is always derived from the activity ledger, never from client input.
 */
export const XP_PER_LEVEL = 1000;

export interface LevelInfo {
  level: number;
  levelTitle: string;
  xpIntoLevel: number;
  xpPerLevel: number;
}

export function levelFor(totalXp: number): LevelInfo {
  const xp = Math.max(0, Math.floor(totalXp));
  const level = 1 + Math.floor(xp / XP_PER_LEVEL);
  return { level, levelTitle: titleFor(level), xpIntoLevel: xp % XP_PER_LEVEL, xpPerLevel: XP_PER_LEVEL };
}

export function titleFor(level: number): string {
  if (level < 5) return 'Explorer';
  if (level < 10) return 'Trailblazer';
  return 'Pathfinder';
}

/** "Offline" stat (decision D5): estimated quest minutes credited, floored to whole hours. */
export function offlineHours(minutesCredited: number): number {
  return Math.floor(Math.max(0, minutesCredited) / 60);
}
