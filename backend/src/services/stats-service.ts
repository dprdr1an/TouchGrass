import { sql } from 'kysely';
import type { Executor } from '../db/database.js';
import { levelFor, offlineHours, type LevelInfo } from '../domain/progression.js';
import { currentStreak } from '../domain/streak.js';
import { localDate } from '../domain/time.js';

export interface UserStats extends LevelInfo {
  totalXp: number;
  streakDays: number;
  questsCompleted: number;
  offlineHours: number;
}

/** All progression numbers come from authoritative rows, never from stored counters. */
export async function getUserStats(db: Executor, userId: string, timeZone: string, now: Date): Promise<UserStats> {
  const xp = await db
    .selectFrom('activity_events')
    .select(sql<number>`coalesce(sum(xp_delta), 0)::int`.as('total'))
    .where('user_id', '=', userId)
    .executeTakeFirstOrThrow();

  const completed = await db
    .selectFrom('user_quests')
    .select([
      // Only XP-earning completions count (a same-day repeat is history only, decision D4).
      sql<number>`count(*) filter (where xp_awarded > 0)::int`.as('count'),
      sql<number>`coalesce(sum(minutes_credited), 0)::int`.as('minutes'),
    ])
    .where('user_id', '=', userId)
    .where('status', '=', 'completed')
    .executeTakeFirstOrThrow();

  // Enough history to measure any realistic streak; anything longer is capped here.
  const days = await db
    .selectFrom('user_quests')
    .select('completion_local_date')
    .distinct()
    .where('user_id', '=', userId)
    .where('status', '=', 'completed')
    .orderBy('completion_local_date', 'desc')
    .limit(1000)
    .execute();

  const streakDays = currentStreak(
    days.map((d) => d.completion_local_date!).filter(Boolean),
    localDate(now, timeZone),
  );

  return {
    totalXp: xp.total,
    ...levelFor(xp.total),
    streakDays,
    questsCompleted: completed.count,
    offlineHours: offlineHours(completed.minutes),
  };
}
