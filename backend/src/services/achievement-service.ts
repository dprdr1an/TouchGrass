import { sql } from 'kysely';
import type { Executor } from '../db/database.js';
import { EARLY_BEFORE_HOUR, NIGHT_FROM_HOUR, isUnlocked, type AchievementMetrics } from '../domain/achievements.js';
import type { UserStats } from './stats-service.js';

export interface UnlockedAchievement {
  id: string;
  slug: string;
  name: string;
}

export async function metricsFor(db: Executor, userId: string, timeZone: string, stats: UserStats): Promise<AchievementMetrics> {
  const agg = await db
    .selectFrom('user_quests as uq')
    .innerJoin('quests as q', 'q.id', 'uq.quest_id')
    .select([
      sql<number>`count(distinct uq.quest_id)::int`.as('distinct_quests'),
      sql<number>`count(*) filter (where q.is_group)::int`.as('group_count'),
      sql<number>`count(*) filter (where extract(hour from uq.completed_at at time zone ${timeZone}) < ${sql.lit(EARLY_BEFORE_HOUR)})::int`.as('early'),
      sql<number>`count(*) filter (where extract(hour from uq.completed_at at time zone ${timeZone}) >= ${sql.lit(NIGHT_FROM_HOUR)})::int`.as('night'),
    ])
    .where('uq.user_id', '=', userId)
    .where('uq.status', '=', 'completed')
    .where('uq.xp_awarded', '>', 0)
    .executeTakeFirstOrThrow();

  const categories = await db
    .selectFrom('user_quests as uq')
    .innerJoin('quests as q', 'q.id', 'uq.quest_id')
    .select(['q.category', sql<number>`count(*)::int`.as('n')])
    .where('uq.user_id', '=', userId)
    .where('uq.status', '=', 'completed')
    .where('uq.xp_awarded', '>', 0)
    .groupBy('q.category')
    .execute();

  return {
    questsCompleted: stats.questsCompleted,
    distinctQuestsCompleted: agg.distinct_quests,
    streakDays: stats.streakDays,
    byCategory: Object.fromEntries(categories.map((c) => [c.category, c.n])),
    groupQuestsCompleted: agg.group_count,
    earlyCheckIns: agg.early,
    nightCheckIns: agg.night,
    offlineHours: stats.offlineHours,
    level: stats.level,
  };
}

/**
 * Unlocks every newly satisfied achievement inside the caller's transaction, writing the
 * ledger event and a notification for each. Safe to call repeatedly: already-unlocked badges
 * are skipped, and the (user, achievement) primary key prevents duplicates.
 */
export async function unlockAchievements(
  tx: Executor,
  userId: string,
  timeZone: string,
  stats: UserStats,
  now: Date,
): Promise<UnlockedAchievement[]> {
  const locked = await tx
    .selectFrom('achievements as a')
    .selectAll('a')
    .where(({ not, exists, selectFrom }) =>
      not(
        exists(
          selectFrom('user_achievements as ua')
            .select(sql`1`.as('one'))
            .whereRef('ua.achievement_id', '=', 'a.id')
            .where('ua.user_id', '=', userId),
        ),
      ),
    )
    .orderBy('a.sort_order')
    .execute();
  if (locked.length === 0) return [];

  const metrics = await metricsFor(tx, userId, timeZone, stats);
  const unlocked: UnlockedAchievement[] = [];
  for (const a of locked) {
    if (!isUnlocked({ criteriaType: a.criteria_type, threshold: a.threshold, criteriaParam: a.criteria_param }, metrics)) continue;
    const inserted = await tx
      .insertInto('user_achievements')
      .values({ user_id: userId, achievement_id: a.id, unlocked_at: now })
      .onConflict((oc) => oc.columns(['user_id', 'achievement_id']).doNothing())
      .returning('achievement_id')
      .executeTakeFirst();
    if (!inserted) continue;
    await tx
      .insertInto('activity_events')
      .values({ user_id: userId, type: 'achievement_unlocked', achievement_id: a.id, user_quest_id: null, quest_id: null, metadata: null, created_at: now })
      .execute();
    await tx
      .insertInto('notifications')
      .values({
        user_id: userId,
        type: 'achievement_unlocked',
        title: 'New badge unlocked!',
        body: `${a.name} is yours. ${a.description}.`,
        target_type: 'achievements',
        target_id: a.id,
        created_at: now,
      })
      .execute();
    unlocked.push({ id: a.id, slug: a.slug, name: a.name });
  }
  return unlocked;
}
