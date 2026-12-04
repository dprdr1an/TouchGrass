import type { Database } from '../database.js';
import { SEED_ACHIEVEMENTS, SEED_CHALLENGES, SEED_QUESTS } from './data.js';

export interface SeedResult {
  quests: number;
  achievements: number;
  challenges: number;
}

/**
 * Idempotent development seed: upserts the quest and achievement catalogs keyed by slug,
 * so IDs stay stable across runs. Creates no users and no passwords.
 */
export async function runSeed(db: Database, options: { now?: Date } = {}): Promise<SeedResult> {
  const now = options.now ?? new Date();
  return db.transaction().execute(async (tx) => {
    for (const q of SEED_QUESTS) {
      const values = {
        slug: q.slug,
        title: q.title,
        description: q.description,
        category: q.category,
        difficulty: q.difficulty,
        xp_reward: q.xpReward,
        duration_minutes: q.durationMinutes,
        distance_label: q.distanceLabel,
        location_label: q.locationLabel,
        is_at_home: q.isAtHome ?? false,
        is_group: q.isGroup ?? false,
        availability_label: q.availabilityLabel ?? null,
        completion_window_hours: q.completionWindowHours ?? null,
        tip: q.tip,
        image_key: q.imageKey ?? 'hike',
        is_active: true,
        featured_rank: q.featuredRank ?? null,
      };
      const { slug: _slug, ...updates } = values;
      const row = await tx
        .insertInto('quests')
        .values(values)
        .onConflict((oc) => oc.column('slug').doUpdateSet(updates))
        .returning('id')
        .executeTakeFirstOrThrow();

      await tx.deleteFrom('quest_steps').where('quest_id', '=', row.id).execute();
      await tx
        .insertInto('quest_steps')
        .values(q.steps.map((body, i) => ({ quest_id: row.id, position: i + 1, body })))
        .execute();
    }

    for (const [index, a] of SEED_ACHIEVEMENTS.entries()) {
      const values = {
        slug: a.slug,
        name: a.name,
        description: a.description,
        icon_key: a.iconKey,
        criteria_type: a.criteriaType,
        threshold: a.threshold,
        criteria_param: a.criteriaParam ?? null,
        sort_order: index + 1,
      };
      const { slug: _slug, ...updates } = values;
      await tx
        .insertInto('achievements')
        .values(values)
        .onConflict((oc) => oc.column('slug').doUpdateSet(updates))
        .execute();
    }

    // Challenge windows are set relative to the first seed run and are never moved by later
    // runs, so existing memberships keep their meaning. Text, goal and image do update.
    const day = 86_400_000;
    for (const c of SEED_CHALLENGES) {
      const startsAt = new Date(now.getTime() + c.startOffsetDays * day);
      const content = {
        title: c.title,
        description: c.description,
        image_key: c.imageKey,
        metric: c.metric,
        metric_param: c.metricParam ?? null,
        target: c.target,
      };
      await tx
        .insertInto('challenges')
        .values({ slug: c.slug, ...content, starts_at: startsAt, ends_at: new Date(startsAt.getTime() + c.durationDays * day) })
        .onConflict((oc) => oc.column('slug').doUpdateSet(content))
        .execute();
    }

    return { quests: SEED_QUESTS.length, achievements: SEED_ACHIEVEMENTS.length, challenges: SEED_CHALLENGES.length };
  });
}

/** Refuses to touch anything but an explicitly opted-in, non-production database. */
export function seedGuard(env: NodeJS.ProcessEnv): string | null {
  if ((env.NODE_ENV ?? 'development') === 'production') return 'Refusing to seed: NODE_ENV is production.';
  if (env.SEED_ALLOW !== 'true') return 'Refusing to seed: set SEED_ALLOW=true for a local development database.';
  if (!env.DATABASE_URL) return 'DATABASE_URL is required.';
  return null;
}
