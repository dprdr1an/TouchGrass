import type { ChallengeMetric } from '../db/types.js';

export type ChallengeStatus = 'upcoming' | 'active' | 'ended';

export function challengeStatus(startsAt: Date, endsAt: Date, now: Date): ChallengeStatus {
  if (now.getTime() < startsAt.getTime()) return 'upcoming';
  if (now.getTime() < endsAt.getTime()) return 'active';
  return 'ended';
}

/** "Complete 5 quests", "Earn 1,000 XP", "Spend 240 minutes outside (self-reported)" */
export function goalLabel(metric: ChallengeMetric, target: number, param: string | null): string {
  const n = target.toLocaleString('en-US');
  switch (metric) {
    case 'quests_completed':
      return param
        ? `Complete ${n} ${param === 'Outdoors' ? 'outdoor' : param.toLowerCase()} quest${target === 1 ? '' : 's'}`
        : `Complete ${n} quest${target === 1 ? '' : 's'}`;
    case 'xp_earned':
      return `Earn ${n} XP`;
    case 'outdoor_minutes':
      return target % 60 === 0
        ? `Log ${target / 60} hour${target === 60 ? '' : 's'} outside`
        : `Log ${n} minutes outside`;
  }
}

/**
 * Progress counts activity in [max(joined_at, starts_at), min(ends_at, now)] (both ends inclusive).
 * Leaving and rejoining keeps the original joined_at, so it neither resets nor inflates.
 */
export function progressWindow(joinedAt: Date, startsAt: Date, endsAt: Date, now: Date): { from: Date; to: Date } | null {
  const from = new Date(Math.max(joinedAt.getTime(), startsAt.getTime()));
  const to = new Date(Math.min(endsAt.getTime(), now.getTime()));
  return to.getTime() > from.getTime() ? { from, to } : null;
}
