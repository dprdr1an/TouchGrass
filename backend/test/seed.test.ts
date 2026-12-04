import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { QUEST_IMAGE_KEYS, SEED_ACHIEVEMENTS, SEED_CHALLENGES, SEED_QUESTS } from '../src/db/seed/data.js';
import { runSeed, seedGuard } from '../src/db/seed/seed.js';
import { createTestDatabase, type TestDatabase } from './helpers/db.js';

describe('seed', () => {
  let t: TestDatabase;
  beforeAll(async () => {
    t = await createTestDatabase();
  });
  afterAll(async () => t.destroy());

  it('is idempotent and keeps IDs stable', async () => {
    await runSeed(t.db);
    const first = await t.db.selectFrom('quests').select(['id', 'slug']).orderBy('slug').execute();
    const firstAchievements = await t.db.selectFrom('achievements').select(['id', 'slug']).orderBy('slug').execute();

    await runSeed(t.db);
    const second = await t.db.selectFrom('quests').select(['id', 'slug']).orderBy('slug').execute();
    const secondAchievements = await t.db.selectFrom('achievements').select(['id', 'slug']).orderBy('slug').execute();

    expect(first).toHaveLength(SEED_QUESTS.length);
    expect(second).toEqual(first);
    expect(firstAchievements).toHaveLength(SEED_ACHIEVEMENTS.length);
    expect(secondAchievements).toEqual(firstAchievements);

    const steps = await t.db.selectFrom('quest_steps').select((eb) => eb.fn.countAll<string>().as('n')).executeTakeFirstOrThrow();
    expect(Number(steps.n)).toBe(SEED_QUESTS.reduce((n, q) => n + q.steps.length, 0));
  });

  it('seeds challenge definitions without members, and never moves their dates on re-seed', async () => {
    const first = await t.db.selectFrom('challenges').select(['slug', 'starts_at', 'ends_at']).orderBy('slug').execute();
    expect(first).toHaveLength(SEED_CHALLENGES.length);
    await runSeed(t.db, { now: new Date(Date.now() + 30 * 86_400_000) });
    const again = await t.db.selectFrom('challenges').select(['slug', 'starts_at', 'ends_at']).orderBy('slug').execute();
    expect(again).toEqual(first);
    expect(await t.db.selectFrom('challenge_memberships').selectAll().execute()).toEqual([]);
  });

  it('creates no users', async () => {
    expect(await t.db.selectFrom('users').selectAll().execute()).toEqual([]);
  });

  it('has unique slugs and sensible values', () => {
    expect(new Set(SEED_QUESTS.map((q) => q.slug)).size).toBe(SEED_QUESTS.length);
    expect(new Set(SEED_ACHIEVEMENTS.map((a) => a.slug)).size).toBe(SEED_ACHIEVEMENTS.length);
    for (const q of SEED_QUESTS) {
      expect(q.steps.length).toBeGreaterThan(0);
      expect(q.xpReward).toBeGreaterThan(0);
    }
  });

  it('gives every quest its own provider-neutral image key', async () => {
    const keys = SEED_QUESTS.map((q) => q.imageKey);
    expect(new Set(keys).size).toBe(SEED_QUESTS.length);
    for (const k of keys) {
      expect(QUEST_IMAGE_KEYS).toContain(k);
      expect(k).toMatch(/^[a-z_]+$/);
    }
    expect([...QUEST_IMAGE_KEYS].sort()).toEqual([...keys].sort());
    const rows = await t.db.selectFrom('quests').select(['slug', 'image_key']).execute();
    for (const q of SEED_QUESTS) expect(rows.find((r) => r.slug === q.slug)?.image_key).toBe(q.imageKey);
  });

  it('refuses production or non-opted-in databases', () => {
    const url = 'postgres://x';
    expect(seedGuard({ NODE_ENV: 'production', SEED_ALLOW: 'true', DATABASE_URL: url })).toMatch(/production/);
    expect(seedGuard({ DATABASE_URL: url })).toMatch(/SEED_ALLOW/);
    expect(seedGuard({ SEED_ALLOW: 'true' })).toMatch(/DATABASE_URL/);
    expect(seedGuard({ SEED_ALLOW: 'true', DATABASE_URL: url })).toBeNull();
  });
});
