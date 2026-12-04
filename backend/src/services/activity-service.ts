import { sql } from 'kysely';
import type { Executor } from '../db/database.js';

export interface ActivityItem {
  id: string;
  type: string;
  xpDelta: number;
  createdAt: string;
  quest: { id: string; title: string } | null;
  achievement: { id: string; name: string } | null;
  challenge: { id: string; title: string } | null;
  level: number | null;
  minutes: number | null;
}

/** The user's activity ledger, newest first, with related names resolved. */
export async function loadActivity(db: Executor, userId: string, limit: number, offset = 0): Promise<{ items: ActivityItem[]; total: number }> {
  const total = await db
    .selectFrom('activity_events')
    .select(sql<number>`count(*)::int`.as('n'))
    .where('user_id', '=', userId)
    .executeTakeFirstOrThrow();
  const rows = await db
    .selectFrom('activity_events as e')
    .leftJoin('quests as q', 'q.id', 'e.quest_id')
    .leftJoin('achievements as a', 'a.id', 'e.achievement_id')
    .leftJoin('challenges as c', 'c.id', 'e.challenge_id')
    .select([
      'e.id', 'e.type', 'e.xp_delta', 'e.created_at', 'e.metadata',
      'q.id as quest_id', 'q.title as quest_title',
      'a.id as achievement_id', 'a.name as achievement_name',
      'c.id as challenge_id', 'c.title as challenge_title',
    ])
    .where('e.user_id', '=', userId)
    .orderBy('e.created_at', 'desc')
    .orderBy('e.id', 'desc')
    .limit(limit)
    .offset(offset)
    .execute();
  return {
    total: total.n,
    items: rows.map((r) => ({
      id: r.id,
      type: r.type,
      xpDelta: r.xp_delta,
      createdAt: r.created_at.toISOString(),
      quest: r.quest_id && r.quest_title ? { id: r.quest_id, title: r.quest_title } : null,
      achievement: r.achievement_id && r.achievement_name ? { id: r.achievement_id, name: r.achievement_name } : null,
      challenge: r.challenge_id && r.challenge_title ? { id: r.challenge_id, title: r.challenge_title } : null,
      level: typeof r.metadata?.level === 'number' ? r.metadata.level : null,
      minutes: typeof r.metadata?.minutes === 'number' ? r.metadata.minutes : null,
    })),
  };
}
