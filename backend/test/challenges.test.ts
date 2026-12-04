import { afterAll, beforeAll, beforeEach, describe, expect, it } from 'vitest';
import { createTestApp, type TestApp } from './helpers/app.js';
import { questIdBySlug, registerUser, relogin, type Session } from './helpers/users.js';

const NOW = new Date('2026-03-04T02:00:00Z'); // seed time; challenge windows are relative to it
const DAY = 86_400_000;
const MIN = 60_000;

describe('community challenges', () => {
  let t: TestApp;
  let s: Session;
  const ids: Record<string, string> = {};

  beforeAll(async () => {
    t = await createTestApp({ now: NOW });
    for (const c of await t.db.selectFrom('challenges').select(['id', 'slug']).execute()) ids[c.slug] = c.id;
  });
  afterAll(async () => t.close());
  beforeEach(async () => {
    t.clock.now = NOW;
    s = await registerUser(t.app, { timezone: 'Asia/Manila' });
  });

  const at = async (time: Date, ...sessions: Session[]) => {
    t.clock.now = time;
    s = await relogin(t.app, s);
    return Promise.all(sessions.map((x) => relogin(t.app, x)));
  };
  const get = async (url: string, session: Session | null = s) => {
    const res = await t.app.inject({ method: 'GET', url, headers: session ? session.auth : {} });
    expect(res.statusCode, res.body).toBe(200);
    return res.json();
  };
  const join = (slug: string, session = s) =>
    t.app.inject({ method: 'POST', url: `/api/v1/challenges/${ids[slug]}/join`, headers: session.auth, payload: {} });
  const leave = (slug: string, session = s) =>
    t.app.inject({ method: 'DELETE', url: `/api/v1/challenges/${ids[slug]}/join`, headers: session.auth, payload: {} });
  const detail = (slug: string, session: Session | null = s) => get(`/api/v1/challenges/${ids[slug]}`, session);
  const completeQuest = async (slug: string) => {
    const questId = await questIdBySlug(t.app, slug);
    const uq = (await t.app.inject({ method: 'POST', url: '/api/v1/me/quests', headers: s.auth, payload: { questId } })).json();
    const res = await t.app.inject({ method: 'POST', url: `/api/v1/me/quests/${uq.id}/check-in`, headers: s.auth, payload: {} });
    expect(res.statusCode).toBe(200);
  };

  it('lists active, upcoming and ended challenges with goals from real definitions', async () => {
    const active = await get('/api/v1/challenges?status=active', null);
    expect(active.items.map((c: { slug: string }) => c.slug)).toEqual(['weekend-outside', 'trail-explorer', 'xp-sprint']);
    expect(active.items[1]).toMatchObject({
      title: 'Trail Explorer Challenge', goalLabel: 'Complete 5 outdoor quests', durationDays: 7, status: 'active',
      participantsCount: 0, membership: null, progress: null,
    });
    expect((await get('/api/v1/challenges?status=upcoming', null)).items.map((c: { slug: string }) => c.slug)).toEqual(['social-season']);
    expect((await get('/api/v1/challenges?status=ended', null)).items).toEqual([]);
  });

  it('joins idempotently; member counts come from membership records', async () => {
    const first = await join('trail-explorer');
    expect(first.statusCode).toBe(201);
    expect(first.json()).toMatchObject({ participantsCount: 1, membership: { joinedAt: NOW.toISOString() }, progress: { current: 0, target: 5, completed: false } });
    const again = await join('trail-explorer');
    expect(again.statusCode).toBe(200);
    expect(again.json().participantsCount).toBe(1);

    const results = await Promise.all(Array.from({ length: 5 }, () => join('xp-sprint')));
    expect(results.filter((r) => r.statusCode === 201)).toHaveLength(1);
    const rows = await t.db.selectFrom('challenge_memberships').selectAll().where('user_id', '=', s.userId).execute();
    expect(rows).toHaveLength(2);

    const other = await registerUser(t.app);
    await join('trail-explorer', other);
    expect((await detail('trail-explorer', null)).participantsCount).toBe(2);
    expect((await detail('trail-explorer', null)).membership).toBeNull();
  });

  it('leaves idempotently, and rejoining keeps the original join time', async () => {
    await join('xp-sprint');
    await at(new Date(NOW.getTime() + DAY));
    expect((await leave('xp-sprint')).statusCode).toBe(204);
    expect((await leave('xp-sprint')).statusCode).toBe(204);
    expect((await detail('xp-sprint')).membership).toBeNull();
    expect((await get('/api/v1/me/challenges')).items).toEqual([]);

    const rejoined = await join('xp-sprint');
    expect(rejoined.statusCode).toBe(201);
    expect(rejoined.json().membership.joinedAt).toBe(NOW.toISOString());
  });

  it('join and leave take a {} JSON body; the bodyless form-encoded request Android would send is a 415', async () => {
    const url = `/api/v1/challenges/${ids['xp-sprint']}/join`;
    const form = { ...s.auth, 'content-type': 'application/x-www-form-urlencoded' };
    expect((await t.app.inject({ method: 'POST', url, headers: form, payload: '' })).statusCode).toBe(415);
    expect((await t.app.inject({ method: 'POST', url, headers: s.auth })).statusCode).toBe(400);
    expect((await join('xp-sprint')).statusCode).toBe(201);
    expect((await t.app.inject({ method: 'DELETE', url, headers: form, payload: '' })).statusCode).toBe(415);
    expect((await detail('xp-sprint')).membership).not.toBeNull();
    expect((await leave('xp-sprint')).statusCode).toBe(204);
  });

  it('allows joining upcoming challenges; progress waits for the start', async () => {
    const res = await join('social-season');
    expect(res.json()).toMatchObject({ status: 'upcoming', progress: { current: 0 } });
    await completeQuest('picnic-with-friends'); // Social, but before the challenge starts
    expect((await detail('social-season')).progress.current).toBe(0);
  });

  it('derives progress from completed quests after joining, filtered by category', async () => {
    await completeQuest('golden-hour-walk'); // before joining: doesn't count
    await at(new Date(NOW.getTime() + MIN));
    await join('trail-explorer');
    await at(new Date(NOW.getTime() + 2 * MIN));
    await completeQuest('tree-spotting'); // Outdoors
    await completeQuest('bird-watching'); // Outdoors
    await completeQuest('cloud-watching'); // Relax: not this challenge
    expect((await detail('trail-explorer')).progress).toEqual({ current: 2, target: 5, percent: 40, completed: false });
  });

  it('derives XP and self-reported outdoor minutes from authoritative records only', async () => {
    const other = await registerUser(t.app);
    await join('xp-sprint');
    await join('weekend-outside');
    await at(new Date(NOW.getTime() + MIN));
    await completeQuest('hilltop-hike'); // 400 XP

    const sid = (await t.app.inject({ method: 'POST', url: '/api/v1/me/outdoor-sessions', headers: s.auth, payload: {} })).json().id;
    const [o] = await at(new Date(NOW.getTime() + 91 * MIN), other);
    await t.app.inject({ method: 'POST', url: `/api/v1/me/outdoor-sessions/${sid}/finish`, headers: s.auth, payload: {} });
    // Someone else's session never counts for you.
    const osid = (await t.app.inject({ method: 'POST', url: '/api/v1/me/outdoor-sessions', headers: o!.auth, payload: {} })).json().id;
    await t.app.inject({ method: 'POST', url: `/api/v1/me/outdoor-sessions/${osid}/finish`, headers: o!.auth, payload: {} });

    expect((await detail('xp-sprint')).progress).toMatchObject({ current: 400, target: 2000, percent: 20 });
    expect((await detail('weekend-outside')).progress).toMatchObject({ current: 90, target: 240 });

    const mine = await get('/api/v1/me/challenges');
    expect(mine.items.map((c: { slug: string }) => c.slug).sort()).toEqual(['weekend-outside', 'xp-sprint']);
  });

  it('freezes ended challenges: no joining or leaving, progress stays visible', async () => {
    await join('weekend-outside');
    await at(new Date(NOW.getTime() + 4 * DAY)); // after the 3-day window
    const joinLate = await join('trail-explorer');
    expect(joinLate.statusCode).toBe(201); // still running (7-day window)
    const ended = await join('weekend-outside');
    expect(ended.statusCode).toBe(200); // already a member: returns membership
    const newcomer = await registerUser(t.app);
    const res = await join('weekend-outside', newcomer);
    expect(res.statusCode).toBe(409);
    expect(res.json().error.code).toBe('CHALLENGE_ENDED');
    expect((await leave('weekend-outside')).statusCode).toBe(409);

    const mine = await get('/api/v1/me/challenges');
    expect(mine.items.at(-1)).toMatchObject({ slug: 'weekend-outside', status: 'ended' });
    expect((await get('/api/v1/challenges?status=ended', null)).items.map((c: { slug: string }) => c.slug)).toContain('weekend-outside');
  });

  it('records joins in your activity and hides other users', async () => {
    await join('trail-explorer');
    const activity = await get('/api/v1/me/activity');
    expect(activity.items[0]).toMatchObject({ type: 'challenge_joined', challenge: { title: 'Trail Explorer Challenge' } });
    const other = await registerUser(t.app);
    expect((await get('/api/v1/me/challenges', other)).items).toEqual([]);
  });

  it('404s for unknown or deactivated challenges and requires sign-in to join', async () => {
    expect((await t.app.inject({ method: 'GET', url: '/api/v1/challenges/00000000-0000-4000-8000-000000000000' })).statusCode).toBe(404);
    expect((await t.app.inject({ method: 'POST', url: `/api/v1/challenges/${ids['xp-sprint']}/join`, payload: {} })).statusCode).toBe(401);
    await t.db.updateTable('challenges').set({ is_active: false }).where('slug', '=', 'xp-sprint').execute();
    try {
      expect((await t.app.inject({ method: 'GET', url: `/api/v1/challenges/${ids['xp-sprint']}` })).statusCode).toBe(404);
      expect((await join('xp-sprint')).json().error.code).toBe('CHALLENGE_UNAVAILABLE');
    } finally {
      await t.db.updateTable('challenges').set({ is_active: true }).where('slug', '=', 'xp-sprint').execute();
    }
  });
});
