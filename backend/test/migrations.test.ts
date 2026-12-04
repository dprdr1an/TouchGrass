import { sql } from 'kysely';
import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { migrateToLatest, MIGRATION_NAMES } from '../src/db/migrator.js';
import { createTestDatabase, type TestDatabase } from './helpers/db.js';

describe('migrations', () => {
  let t: TestDatabase;
  beforeAll(async () => {
    t = await createTestDatabase({ migrate: false });
  });
  afterAll(async () => t.destroy());

  it('builds the full schema from an empty database and records history', async () => {
    const results = await migrateToLatest(t.db);
    expect(results.map((r) => [r.migrationName, r.status])).toEqual(MIGRATION_NAMES.map((n) => [n, 'Success']));

    const tables = await sql<{ table_name: string }>`
      select table_name from information_schema.tables
      where table_schema = 'public' and table_type = 'BASE TABLE' order by table_name`.execute(t.db);
    expect(tables.rows.map((r) => r.table_name)).toEqual([
      'achievements', 'activity_events', 'challenge_memberships', 'challenges', 'kysely_migration', 'kysely_migration_lock',
      'notifications', 'outdoor_sessions', 'quest_steps', 'quests', 'refresh_tokens', 'user_achievements', 'user_quests', 'users',
    ]);
  });

  it('is a no-op when re-run', async () => {
    expect(await migrateToLatest(t.db)).toEqual([]);
  });

  describe('constraints', () => {
    let userId: string;
    let questId: string;
    beforeAll(async () => {
      userId = (
        await t.db
          .insertInto('users')
          .values({ email: 'a@example.com', password_hash: 'x', first_name: 'A', timezone: 'UTC' })
          .returning('id')
          .executeTakeFirstOrThrow()
      ).id;
      questId = (
        await t.db
          .insertInto('quests')
          .values({
            slug: 'q-one', title: 'Q', description: 'd', category: 'Outdoors', difficulty: 'Easy',
            xp_reward: 10, duration_minutes: 10, distance_label: '1 mi', location_label: 'x', tip: 't',
            featured_rank: null, availability_label: null, completion_window_hours: null,
          })
          .returning('id')
          .executeTakeFirstOrThrow()
      ).id;
    });

    it('rejects un-normalized or duplicate emails', async () => {
      await expect(
        t.db.insertInto('users').values({ email: 'B@Example.com', password_hash: 'x', first_name: 'B', timezone: 'UTC' }).execute(),
      ).rejects.toThrow(/users_email_normalized/);
      await expect(
        t.db.insertInto('users').values({ email: 'a@example.com', password_hash: 'x', first_name: 'A2', timezone: 'UTC' }).execute(),
      ).rejects.toThrow(/users_email_key/);
    });

    it('rejects bad quest slugs and out-of-range XP', async () => {
      const q = {
        title: 'Q', description: 'd', category: 'Outdoors' as const, difficulty: 'Easy' as const, duration_minutes: 10,
        distance_label: '1', location_label: 'x', tip: 't', featured_rank: null, availability_label: null, completion_window_hours: null,
      };
      await expect(t.db.insertInto('quests').values({ ...q, slug: 'Bad Slug', xp_reward: 10 }).execute()).rejects.toThrow(/quests_slug_format/);
      await expect(t.db.insertInto('quests').values({ ...q, slug: 'ok-slug', xp_reward: 0 }).execute()).rejects.toThrow(/quests_xp_range/);
    });

    it('allows only one active assignment per user and quest', async () => {
      const due = new Date(Date.now() + 3600_000);
      await t.db.insertInto('user_quests').values({ user_id: userId, quest_id: questId, due_at: due, xp_awarded: null, minutes_credited: null, completion_local_date: null }).execute();
      await expect(
        t.db.insertInto('user_quests').values({ user_id: userId, quest_id: questId, due_at: due, xp_awarded: null, minutes_credited: null, completion_local_date: null }).execute(),
      ).rejects.toThrow(/user_quests_one_active_idx/);
    });

    it('enforces status/timestamp consistency on assignments', async () => {
      await expect(
        t.db
          .insertInto('user_quests')
          .values({
            user_id: userId, quest_id: questId, status: 'completed', due_at: new Date(Date.now() + 3600_000),
            xp_awarded: null, minutes_credited: null, completion_local_date: null,
          })
          .execute(),
      ).rejects.toThrow(/user_quests_status_fields/);
    });

    it('returns DATE columns as plain YYYY-MM-DD strings', async () => {
      const r = await sql<{ d: string }>`select date '2026-03-01' as d`.execute(t.db);
      expect(r.rows[0]!.d).toBe('2026-03-01');
    });
  });
});
