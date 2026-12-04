import { afterAll, beforeAll, beforeEach, describe, expect, it } from 'vitest';
import { createTestApp, type TestApp } from './helpers/app.js';
import { questIdBySlug, registerUser, relogin, type Session } from './helpers/users.js';

// Wednesday 4 March 2026, 10:00 in Manila (UTC+8).
const WED_10AM = new Date('2026-03-04T02:00:00Z');
const MIN = 60_000;
const HOUR = 3_600_000;

describe('self-reported outdoor sessions and weekly progress', () => {
  let t: TestApp;
  let s: Session;

  beforeAll(async () => {
    t = await createTestApp({ now: WED_10AM });
  });
  afterAll(async () => t.close());
  beforeEach(async () => {
    t.clock.now = WED_10AM;
    s = await registerUser(t.app, { timezone: 'Asia/Manila' });
  });

  const at = async (time: Date) => {
    t.clock.now = time;
    s = await relogin(t.app, s);
  };
  const start = (session = s) => t.app.inject({ method: 'POST', url: '/api/v1/me/outdoor-sessions', headers: session.auth, payload: {} });
  const finish = (id: string, session = s) =>
    t.app.inject({ method: 'POST', url: `/api/v1/me/outdoor-sessions/${id}/finish`, headers: session.auth, payload: {} });
  const progress = async (query = '', session = s) => {
    const res = await t.app.inject({ method: 'GET', url: `/api/v1/me/progress${query}`, headers: session.auth });
    expect(res.statusCode, res.body).toBe(200);
    return res.json();
  };
  /** Runs a session from `from` for `minutes`. */
  const sessionAt = async (from: Date, minutes: number) => {
    await at(from);
    const id = (await start()).json().id;
    await at(new Date(from.getTime() + minutes * MIN));
    const res = await finish(id);
    expect(res.statusCode).toBe(200);
    return res.json();
  };

  describe('sessions', () => {
    it('starts once: a repeated start returns the running session', async () => {
      const first = await start();
      expect(first.statusCode).toBe(201);
      expect(first.json()).toMatchObject({ status: 'active', startedAt: WED_10AM.toISOString(), endedAt: null, creditedMinutes: null, localDate: '2026-03-04' });
      const again = await start();
      expect(again.statusCode).toBe(200);
      expect(again.json().id).toBe(first.json().id);
    });

    it('allows only one running session under concurrent starts', async () => {
      const results = await Promise.all(Array.from({ length: 6 }, () => start()));
      expect(new Set(results.map((r) => r.json().id)).size).toBe(1);
      expect(results.filter((r) => r.statusCode === 201)).toHaveLength(1);
    });

    it('finishes idempotently using server time', async () => {
      const id = (await start()).json().id;
      await at(new Date(WED_10AM.getTime() + 45 * MIN + 30_000));
      const done = await finish(id);
      expect(done.json()).toMatchObject({ status: 'finished', creditedMinutes: 45, capped: false });
      await at(new Date(WED_10AM.getTime() + 3 * HOUR));
      const replay = await finish(id);
      expect(replay.statusCode).toBe(200);
      expect(replay.json()).toEqual(done.json()); // unchanged: no extra time credited
    });

    it('caps credit at 8 hours', async () => {
      const r = await sessionAt(WED_10AM, 10 * 60);
      expect(r).toMatchObject({ creditedMinutes: 480, capped: true });
    });

    it('closes sessions left running over 12 hours with no credit', async () => {
      const id = (await start()).json().id;
      await at(new Date(WED_10AM.getTime() + 13 * HOUR));
      const res = await finish(id);
      expect(res.statusCode).toBe(409);
      expect(res.json().error.code).toBe('SESSION_ABANDONED');
      const list = (await t.app.inject({ method: 'GET', url: '/api/v1/me/outdoor-sessions', headers: s.auth })).json();
      expect(list.items[0]).toMatchObject({ id, status: 'abandoned', creditedMinutes: 0 });
      expect(list.active).toBeNull();
      expect((await start()).statusCode).toBe(201); // a new one can start
    });

    it("keeps sessions private: another user's id is not found", async () => {
      const other = await registerUser(t.app);
      const id = (await start()).json().id;
      expect((await finish(id, other)).statusCode).toBe(404);
      const theirs = (await t.app.inject({ method: 'GET', url: '/api/v1/me/outdoor-sessions', headers: other.auth })).json();
      expect(theirs.items).toEqual([]);
      expect(theirs.active).toBeNull();
    });
  });

  describe('weekly progress', () => {
    it('is honest when empty: zeros, the goal, seven days', async () => {
      const p = await progress();
      expect(p).toMatchObject({ period: 'week', timezone: 'Asia/Manila', start: '2026-03-02', end: '2026-03-08', isCurrentWeek: true });
      expect(p.outdoor).toEqual({ totalMinutes: 0, goalMinutes: 120, goalPercent: 0, sessionsCount: 0, selfReported: true, activeSession: null });
      expect(p.days.map((d: { date: string }) => d.date)).toEqual([
        '2026-03-02', '2026-03-03', '2026-03-04', '2026-03-05', '2026-03-06', '2026-03-07', '2026-03-08',
      ]);
      expect(p.days.every((d: { outdoorMinutes: number }) => d.outdoorMinutes === 0)).toBe(true);
      expect(p.achievements).toHaveLength(9);
      expect(p.achievements[0]).toMatchObject({ slug: 'first-step', unlocked: false, progress: { current: 0, target: 1 } });
      expect(p.recentActivity).toEqual([]);
    });

    it('sums only finished self-reported sessions into daily buckets and goal progress', async () => {
      await sessionAt(new Date('2026-03-02T01:00:00Z'), 30); // Mon 09:00 local
      await sessionAt(new Date('2026-03-04T02:00:00Z'), 45); // Wed
      await sessionAt(new Date('2026-03-04T08:00:00Z'), 15); // Wed again
      await at(new Date('2026-03-05T02:00:00Z'));
      await start(); // running: not counted
      const p = await progress();
      expect(p.outdoor).toMatchObject({ totalMinutes: 90, goalMinutes: 120, goalPercent: 75, sessionsCount: 3 });
      expect(p.outdoor.activeSession.status).toBe('active');
      const byDay = Object.fromEntries(p.days.map((d: { date: string; outdoorMinutes: number }) => [d.date, d.outdoorMinutes]));
      expect(byDay).toMatchObject({ '2026-03-02': 30, '2026-03-04': 60, '2026-03-05': 0 });
      expect(p.recentActivity[0]).toMatchObject({ type: 'outdoor_session_finished', minutes: 15 });
    });

    it('never counts quests or XP as outdoor time', async () => {
      const questId = await questIdBySlug(t.app, 'hilltop-hike'); // 150-minute quest
      const uq = (await t.app.inject({ method: 'POST', url: '/api/v1/me/quests', headers: s.auth, payload: { questId } })).json();
      await t.app.inject({ method: 'POST', url: `/api/v1/me/quests/${uq.id}/check-in`, headers: s.auth, payload: {} });
      const p = await progress();
      expect(p.outdoor.totalMinutes).toBe(0);
      expect(p.days.find((d: { date: string }) => d.date === '2026-03-04').questsCompleted).toBe(1);
      expect(p.achievements[0]).toMatchObject({ slug: 'first-step', unlocked: true });
    });

    it("uses the user's timezone for week boundaries and the session's start day", async () => {
      // Sunday 23:30 Manila = Sunday 15:30 UTC: belongs to the week of Mon 2 March.
      await sessionAt(new Date('2026-03-08T15:30:00Z'), 60); // ends 00:30 Monday local
      // Monday 00:30 Manila = Sunday 16:30 UTC: the NEXT week, although it's still Sunday in UTC.
      await sessionAt(new Date('2026-03-08T16:30:00Z'), 20);

      const thisWeek = await progress('?date=2026-03-04');
      expect(thisWeek.outdoor.totalMinutes).toBe(60);
      expect(thisWeek.days[6]).toMatchObject({ date: '2026-03-08', outdoorMinutes: 60 });
      const nextWeek = await progress('?date=2026-03-09');
      expect(nextWeek).toMatchObject({ start: '2026-03-09', end: '2026-03-15', isCurrentWeek: true });
      expect(nextWeek.outdoor.totalMinutes).toBe(20);
    });

    it('follows the weekly goal from the profile and reports >100% when exceeded', async () => {
      const patched = await t.app.inject({ method: 'PATCH', url: '/api/v1/me', headers: s.auth, payload: { weeklyOutdoorGoalMinutes: 30 } });
      expect(patched.json().weeklyOutdoorGoalMinutes).toBe(30);
      await sessionAt(WED_10AM, 45);
      expect((await progress()).outdoor).toMatchObject({ goalMinutes: 30, goalPercent: 150 });
      const bad = await t.app.inject({ method: 'PATCH', url: '/api/v1/me', headers: s.auth, payload: { weeklyOutdoorGoalMinutes: 5 } });
      expect(bad.statusCode).toBe(400);
    });

    it('rejects invalid dates and requires sign-in', async () => {
      const bad = await t.app.inject({ method: 'GET', url: '/api/v1/me/progress?date=2026-02-30', headers: s.auth });
      expect(bad.statusCode).toBe(400);
      expect((await t.app.inject({ method: 'GET', url: '/api/v1/me/progress' })).statusCode).toBe(401);
    });

    it("doesn't leak another user's sessions into your totals", async () => {
      const other = await registerUser(t.app, { timezone: 'Asia/Manila' });
      await sessionAt(WED_10AM, 50);
      expect((await progress('', await relogin(t.app, other))).outdoor.totalMinutes).toBe(0);
    });
  });
});
