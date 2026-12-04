import { afterAll, beforeAll, beforeEach, describe, expect, it } from 'vitest';
import { createTestApp, type TestApp } from './helpers/app.js';
import { questIdBySlug, registerUser, relogin, type Session } from './helpers/users.js';

// 10:00 in Manila (UTC+8) on Monday 2 March 2026.
const MORNING = new Date('2026-03-02T02:00:00Z');
const DAY = 86_400_000;

describe('quest lifecycle and progression', () => {
  let t: TestApp;
  let s: Session;
  const ids: Record<string, string> = {};

  beforeAll(async () => {
    t = await createTestApp({ now: MORNING });
    for (const slug of ['golden-hour-walk', 'picnic-with-friends', 'hilltop-hike', 'trail-run-5k', 'bike-to-brunch', 'cloud-watching', 'no-phone-coffee']) {
      ids[slug] = await questIdBySlug(t.app, slug);
    }
  });
  afterAll(async () => t.close());
  beforeEach(async () => {
    t.clock.now = MORNING;
    s = await registerUser(t.app, { timezone: 'Asia/Manila' });
  });

  const accept = (questId: string, session = s) =>
    t.app.inject({ method: 'POST', url: '/api/v1/me/quests', headers: session.auth, payload: { questId } });
  const checkIn = (userQuestId: string, session = s) =>
    t.app.inject({ method: 'POST', url: `/api/v1/me/quests/${userQuestId}/check-in`, headers: session.auth, payload: {} });
  const me = async (session = s) => (await t.app.inject({ method: 'GET', url: '/api/v1/me', headers: session.auth })).json();
  const myQuests = async (status: string, session = s) =>
    (await t.app.inject({ method: 'GET', url: `/api/v1/me/quests?status=${status}`, headers: session.auth })).json();
  const at = async (time: Date) => {
    t.clock.now = time;
    s = await relogin(t.app, s);
  };

  describe('accept', () => {
    it('creates an assignment due at 23:59 local time, and is idempotent while active', async () => {
      const first = await accept(ids['golden-hour-walk']!);
      expect(first.statusCode).toBe(201);
      const uq = first.json();
      expect(uq).toMatchObject({ status: 'active', acceptedAt: MORNING.toISOString(), dueAt: '2026-03-02T15:59:00.000Z', xpAwarded: null });
      expect(uq.quest.slug).toBe('golden-hour-walk');

      const again = await accept(ids['golden-hour-walk']!);
      expect(again.statusCode).toBe(200);
      expect(again.json().id).toBe(uq.id);
      expect((await myQuests('active')).counts).toEqual({ active: 1, completed: 0, expired: 0 });
    });

    it("uses the quest's completion window when it has one", async () => {
      const res = await accept(ids['picnic-with-friends']!); // 72 h window
      expect(res.json().dueAt).toBe(new Date(MORNING.getTime() + 72 * 3_600_000).toISOString());
    });

    it('rejects unknown and inactive quests', async () => {
      expect((await accept('00000000-0000-4000-8000-000000000000')).statusCode).toBe(404);
      expect((await accept('nope')).statusCode).toBe(400);
      await t.db.updateTable('quests').set({ is_active: false }).where('id', '=', ids['cloud-watching']!).execute();
      try {
        const res = await accept(ids['cloud-watching']!);
        expect(res.statusCode).toBe(409);
        expect(res.json().error.code).toBe('QUEST_UNAVAILABLE');
      } finally {
        await t.db.updateTable('quests').set({ is_active: true }).where('id', '=', ids['cloud-watching']!).execute();
      }
    });
  });

  describe('check-in', () => {
    it('awards server XP and updates stats, history, badges and notifications atomically', async () => {
      const uq = (await accept(ids['golden-hour-walk']!)).json();
      const res = await checkIn(uq.id);
      expect(res.statusCode).toBe(200);
      const body = res.json();
      expect(body).toMatchObject({ replayed: false, xpAwarded: 250, leveledUp: false });
      expect(body.userQuest).toMatchObject({ status: 'completed', completedAt: MORNING.toISOString(), xpAwarded: 250 });
      expect(body.stats).toMatchObject({ totalXp: 250, level: 1, xpIntoLevel: 250, streakDays: 1, questsCompleted: 1, offlineHours: 0 });
      expect(body.unlockedAchievements.map((a: { slug: string }) => a.slug)).toEqual(['first-step']);

      const profile = await me();
      expect(profile.stats).toEqual(body.stats);

      const activity = (await t.app.inject({ method: 'GET', url: '/api/v1/me/activity', headers: s.auth })).json();
      expect(activity.items.map((a: { type: string }) => a.type).sort()).toEqual(['achievement_unlocked', 'quest_accepted', 'quest_completed']);
      expect(activity.items.find((a: { type: string }) => a.type === 'quest_completed').xpDelta).toBe(250);

      const notes = (await t.app.inject({ method: 'GET', url: '/api/v1/me/notifications', headers: s.auth })).json();
      expect(notes.items.map((n: { type: string }) => n.type).sort()).toEqual(['achievement_unlocked', 'quest_completed', 'welcome']);
      expect(notes.unreadCount).toBe(3);

      const completed = await myQuests('completed');
      expect(completed.items.map((i: { id: string }) => i.id)).toEqual([uq.id]);
      expect(completed.counts).toEqual({ active: 0, completed: 1, expired: 0 });
    });

    describe('request format (the agreed contract is a {} JSON body)', () => {
      const raw = (userQuestId: string, headers: Record<string, string>, payload?: string) =>
        t.app.inject({ method: 'POST', url: `/api/v1/me/quests/${userQuestId}/check-in`, headers: { ...s.auth, ...headers }, payload });
      const status = async (id: string) =>
        (await myQuests('active')).items.some((i: { id: string }) => i.id === id) ? 'active' : 'not active';

      it('accepts {} sent as application/json', async () => {
        const uq = (await accept(ids['golden-hour-walk']!)).json();
        const res = await raw(uq.id, { 'content-type': 'application/json; charset=utf-8' }, '{}');
        expect(res.statusCode).toBe(200);
        expect(res.json()).toMatchObject({ replayed: false, xpAwarded: 250 });
      });

      it('rejects the empty form-encoded POST that Android HttpURLConnection sends for a bodyless request, changing nothing', async () => {
        const uq = (await accept(ids['golden-hour-walk']!)).json();
        const res = await raw(uq.id, { 'content-type': 'application/x-www-form-urlencoded' }, '');
        expect(res.statusCode).toBe(415);
        expect(res.json().error.code).toBe('UNSUPPORTED_MEDIA_TYPE');
        expect(await status(uq.id)).toBe('active');
        expect((await me()).stats.totalXp).toBe(0);
      });

      it('rejects a missing body and an empty JSON body with structured 400s, changing nothing', async () => {
        const uq = (await accept(ids['golden-hour-walk']!)).json();
        const none = await raw(uq.id, {});
        expect(none.statusCode).toBe(400);
        expect(none.json().error.code).toBe('VALIDATION_ERROR');
        const empty = await raw(uq.id, { 'content-type': 'application/json' }, '');
        expect(empty.statusCode).toBe(400);
        expect(empty.json().error).toMatchObject({ code: 'BAD_REQUEST' });
        const broken = await raw(uq.id, { 'content-type': 'application/json' }, '{"');
        expect(broken.statusCode).toBe(400);
        expect(broken.json().error.code).toBe('BAD_REQUEST');
        expect(await status(uq.id)).toBe('active');
        expect((await me()).stats.totalXp).toBe(0);
      });

      it('ignores any fields a client sends: XP stays server-decided and check-in stays honor-based', async () => {
        const uq = (await accept(ids['golden-hour-walk']!)).json();
        const res = await raw(uq.id, { 'content-type': 'application/json' }, JSON.stringify({ xpAwarded: 9999, lat: 14.5, lng: 121 }));
        expect(res.statusCode).toBe(200);
        expect(res.json().xpAwarded).toBe(250);
        expect((await me()).stats.totalXp).toBe(250);
      });

      it('a retry after a rejected request completes once, and a further retry replays without new XP', async () => {
        const uq = (await accept(ids['golden-hour-walk']!)).json();
        expect((await raw(uq.id, { 'content-type': 'application/x-www-form-urlencoded' }, '')).statusCode).toBe(415);
        const ok = await checkIn(uq.id);
        expect(ok.json()).toMatchObject({ replayed: false, xpAwarded: 250 });
        const again = await checkIn(uq.id);
        expect(again.json()).toMatchObject({ replayed: true, xpAwarded: 250, unlockedAchievements: [] });
        expect((await me()).stats.totalXp).toBe(250);
        expect((await myQuests('completed')).counts).toEqual({ active: 0, completed: 1, expired: 0 });
      });
    });

    it('replays a repeated check-in without awarding again', async () => {
      const uq = (await accept(ids['golden-hour-walk']!)).json();
      await checkIn(uq.id);
      const replay = await checkIn(uq.id);
      expect(replay.statusCode).toBe(200);
      expect(replay.json()).toMatchObject({ replayed: true, xpAwarded: 250, unlockedAchievements: [] });
      expect((await me()).stats.totalXp).toBe(250);
      const events = await t.db.selectFrom('activity_events').select('type').where('user_id', '=', s.userId).where('type', '=', 'quest_completed').execute();
      expect(events).toHaveLength(1);
    });

    it('awards exactly once under concurrent check-ins', async () => {
      const uq = (await accept(ids['hilltop-hike']!)).json();
      const results = await Promise.all(Array.from({ length: 6 }, () => checkIn(uq.id)));
      expect(results.every((r) => r.statusCode === 200)).toBe(true);
      expect(results.filter((r) => r.json().replayed === false)).toHaveLength(1);
      expect((await me()).stats.totalXp).toBe(400);
    });

    it('awards XP for the same quest once per local day; repeats are history only', async () => {
      const first = (await accept(ids['golden-hour-walk']!)).json();
      await checkIn(first.id);
      const second = await accept(ids['golden-hour-walk']!);
      expect(second.statusCode).toBe(201); // re-accept after completion is allowed
      const repeat = (await checkIn(second.json().id)).json();
      expect(repeat.xpAwarded).toBe(0);
      expect(repeat.stats).toMatchObject({ totalXp: 250, questsCompleted: 1 });

      // Next local day it earns XP again and extends the streak.
      await at(new Date(MORNING.getTime() + DAY));
      const third = (await accept(ids['golden-hour-walk']!)).json();
      const next = (await checkIn(third.id)).json();
      expect(next.xpAwarded).toBe(250);
      expect(next.stats).toMatchObject({ totalXp: 500, questsCompleted: 2, streakDays: 2 });
    });

    it('detects level-ups and records them in the ledger and notifications', async () => {
      let last;
      for (const slug of ['hilltop-hike', 'trail-run-5k', 'bike-to-brunch']) {
        const uq = (await accept(ids[slug]!)).json();
        last = (await checkIn(uq.id)).json();
      }
      expect(last.leveledUp).toBe(true);
      expect(last.stats).toMatchObject({ totalXp: 1010, level: 2, xpIntoLevel: 10 });
      const activity = (await t.app.inject({ method: 'GET', url: '/api/v1/me/activity', headers: s.auth })).json();
      expect(activity.items.find((a: { type: string }) => a.type === 'level_up').level).toBe(2);
      const notes = (await t.app.inject({ method: 'GET', url: '/api/v1/me/notifications', headers: s.auth })).json();
      expect(notes.items.some((n: { type: string; title: string }) => n.type === 'level_up' && n.title === 'Level 2!')).toBe(true);
    });

    it('credits estimated quest time to the Offline stat (D5)', async () => {
      const uq = (await accept(ids['hilltop-hike']!)).json(); // 150 minutes
      expect((await checkIn(uq.id)).json().stats.offlineHours).toBe(2);
    });
  });

  describe('expiry', () => {
    it('expires overdue quests on read, with ledger event and notification', async () => {
      const uq = (await accept(ids['golden-hour-walk']!)).json();
      await at(new Date('2026-03-02T16:30:00Z')); // 00:30 next day in Manila
      const active = await myQuests('active');
      expect(active.items).toEqual([]);
      expect(active.counts).toEqual({ active: 0, completed: 0, expired: 1 });
      const expired = await myQuests('expired');
      expect(expired.items[0]).toMatchObject({ id: uq.id, status: 'expired', expiredAt: '2026-03-02T16:30:00.000Z' });

      const res = await checkIn(uq.id);
      expect(res.statusCode).toBe(409);
      expect(res.json().error.code).toBe('QUEST_EXPIRED');
      const notes = (await t.app.inject({ method: 'GET', url: '/api/v1/me/notifications', headers: s.auth })).json();
      expect(notes.items.filter((n: { type: string }) => n.type === 'quest_expired')).toHaveLength(1);
      expect((await me()).stats.totalXp).toBe(0);
    });

    it('expires (and commits) when checking in after the deadline without a prior read', async () => {
      const uq = (await accept(ids['golden-hour-walk']!)).json();
      await at(new Date('2026-03-03T03:00:00Z'));
      expect((await checkIn(uq.id)).statusCode).toBe(409);
      const row = await t.db.selectFrom('user_quests').select(['status']).where('id', '=', uq.id).executeTakeFirstOrThrow();
      expect(row.status).toBe('expired');
      // The quest can be accepted again afterwards.
      expect((await accept(ids['golden-hour-walk']!)).statusCode).toBe(201);
    });
  });

  describe('streaks and time-based badges', () => {
    it('unlocks On Fire after 7 consecutive local days', async () => {
      let res;
      for (let day = 0; day < 7; day++) {
        await at(new Date(MORNING.getTime() + day * DAY));
        const uq = (await accept(ids['cloud-watching']!)).json();
        res = (await checkIn(uq.id)).json();
      }
      expect(res.stats.streakDays).toBe(7);
      expect(res.unlockedAchievements.map((a: { slug: string }) => a.slug)).toContain('on-fire');

      // Skip a whole local day: the streak resets.
      await at(new Date(MORNING.getTime() + 8 * DAY));
      expect((await me()).stats.streakDays).toBe(0);
    });

    it('uses the user\'s timezone for "Early Bird" (before 7 AM local)', async () => {
      await at(new Date('2026-03-01T22:30:00Z')); // 06:30 Manila
      const uq = (await accept(ids['no-phone-coffee']!)).json();
      const res = (await checkIn(uq.id)).json();
      expect(res.unlockedAchievements.map((a: { slug: string }) => a.slug)).toEqual(['first-step', 'early-bird']);
      const achievements = (await t.app.inject({ method: 'GET', url: '/api/v1/me/achievements', headers: s.auth })).json();
      expect(achievements.unlockedCount).toBe(2);
      expect(achievements.items.find((a: { slug: string }) => a.slug === 'early-bird').unlockedAt).toBe('2026-03-01T22:30:00.000Z');
    });
  });

  describe('isolation between users', () => {
    it("can't see or check in to another user's assignments", async () => {
      const other = await registerUser(t.app);
      const uq = (await accept(ids['golden-hour-walk']!)).json();
      const res = await checkIn(uq.id, other);
      expect(res.statusCode).toBe(404);
      expect((await myQuests('active', other)).items).toEqual([]);
      expect((await me(other)).stats.totalXp).toBe(0);
      // Still pending for the owner.
      expect((await myQuests('active')).items.map((i: { id: string }) => i.id)).toEqual([uq.id]);
    });

    it("can't mark another user's notifications as read", async () => {
      const other = await registerUser(t.app);
      const mine = (await t.app.inject({ method: 'GET', url: '/api/v1/me/notifications', headers: s.auth })).json();
      const res = await t.app.inject({ method: 'PATCH', url: '/api/v1/me/notifications/read', headers: other.auth, payload: { ids: [mine.items[0].id] } });
      expect(res.json().updated).toBe(0);
      const after = (await t.app.inject({ method: 'GET', url: '/api/v1/me/notifications', headers: s.auth })).json();
      expect(after.unreadCount).toBe(mine.unreadCount);
    });
  });

  describe('notifications read state', () => {
    it('marks selected or all notifications read', async () => {
      const uq = (await accept(ids['golden-hour-walk']!)).json();
      await checkIn(uq.id);
      const before = (await t.app.inject({ method: 'GET', url: '/api/v1/me/notifications', headers: s.auth })).json();
      expect(before.unreadCount).toBe(3);

      const one = await t.app.inject({ method: 'PATCH', url: '/api/v1/me/notifications/read', headers: s.auth, payload: { ids: [before.items[0].id] } });
      expect(one.json()).toEqual({ updated: 1, unreadCount: 2 });

      const all = await t.app.inject({ method: 'PATCH', url: '/api/v1/me/notifications/read', headers: s.auth, payload: {} });
      expect(all.json()).toEqual({ updated: 2, unreadCount: 0 });
      const after = (await t.app.inject({ method: 'GET', url: '/api/v1/me/notifications', headers: s.auth })).json();
      expect(after.items.every((n: { read: boolean; readAt: string }) => n.read && n.readAt)).toBe(true);
    });
  });
});
