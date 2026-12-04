import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { createTestApp, type TestApp } from './helpers/app.js';
import { questIdBySlug, registerUser } from './helpers/users.js';

describe('quest catalog', () => {
  let t: TestApp;
  beforeAll(async () => {
    t = await createTestApp();
  });
  afterAll(async () => t.close());

  const list = async (query = '', headers: Record<string, string> = {}) => {
    const res = await t.app.inject({ method: 'GET', url: `/api/v1/quests${query}`, headers });
    expect(res.statusCode).toBe(200);
    return res.json() as { items: Array<Record<string, unknown>>; total: number; page: number; pageSize: number };
  };

  it('lists active quests publicly with server totals and pagination', async () => {
    const all = await list('?pageSize=50');
    expect(all.total).toBe(17);
    const page4 = await list('?pageSize=5&page=4');
    expect(page4.items).toHaveLength(2);
    expect(page4.total).toBe(17);
    expect(all.items.every((q) => q.myStatus === null)).toBe(true);
  });

  it('applies the Filters screen options on the server', async () => {
    expect((await list('?category=Outdoors')).total).toBe(7);
    // The prototype's default filter set: Outdoors, under 1 hour, near me, either.
    const defaults = await list('?category=Outdoors&duration=under60&location=near&activity=either');
    expect(defaults.items.map((q) => q.slug).sort()).toEqual(
      ['bike-to-brunch', 'bird-watching', 'golden-hour-walk', 'park-loop-challenge', 'tree-spotting'],
    );
    expect((await list('?location=home')).items.map((q) => q.slug)).toEqual(['plant-something']);
    expect((await list('?difficulty=Hard')).items.map((q) => q.slug).sort()).toEqual(['hilltop-hike', 'trail-run-5k']);
    const group = await list('?activity=group&pageSize=50');
    expect(group.items.every((q) => q.isGroup === true)).toBe(true);
    const halfDay = await list('?duration=halfday');
    expect(halfDay.items.map((q) => q.slug)).toEqual(['hilltop-hike']);
  });

  it('searches title, category and location; wildcards are literal', async () => {
    const park = await list('?q=park&pageSize=50');
    expect(park.total).toBeGreaterThan(0);
    for (const q of park.items) expect(`${q.title} ${q.locationLabel}`.toLowerCase()).toContain('park');
    expect((await list('?q=FOOD')).total).toBe(2);
    expect((await list('?q=%25')).total).toBe(0);
  });

  it('returns the curated list in rank order', async () => {
    const featured = await list('?featured=true');
    expect(featured.items.map((q) => q.slug)).toEqual([
      'golden-hour-walk', 'picnic-with-friends', 'sketch-in-the-park', 'tree-spotting', 'stargazing-session',
    ]);
  });

  it('rejects unknown filter values', async () => {
    const res = await t.app.inject({ method: 'GET', url: '/api/v1/quests?category=Gaming' });
    expect(res.statusCode).toBe(400);
    expect(res.json().error.code).toBe('VALIDATION_ERROR');
  });

  it('shows details with ordered steps; 404 for unknown, 400 for malformed ids', async () => {
    const id = await questIdBySlug(t.app, 'golden-hour-walk');
    const res = await t.app.inject({ method: 'GET', url: `/api/v1/quests/${id}` });
    expect(res.statusCode).toBe(200);
    const body = res.json();
    expect(body.quest.title).toBe('Golden Hour Walk');
    expect(body.steps[0]).toBe('Head to Riverside Park before sunset.');
    expect(body.myAssignment).toBeNull();
    expect((await t.app.inject({ method: 'GET', url: '/api/v1/quests/00000000-0000-4000-8000-000000000000' })).statusCode).toBe(404);
    expect((await t.app.inject({ method: 'GET', url: '/api/v1/quests/not-a-uuid' })).statusCode).toBe(400);
  });

  it('adds your status when signed in, and can hide quests you already hold', async () => {
    const s = await registerUser(t.app);
    const id = await questIdBySlug(t.app, 'tree-spotting');
    await t.app.inject({ method: 'POST', url: '/api/v1/me/quests', headers: s.auth, payload: { questId: id } });

    const mine = await list('?featured=true', s.auth);
    expect(mine.items.find((q) => q.id === id)?.myStatus).toBe('active');
    const filtered = await list('?featured=true&excludeActive=true', s.auth);
    expect(filtered.items.map((q) => q.id)).not.toContain(id);
    expect(filtered.total).toBe(4);

    const detail = (await t.app.inject({ method: 'GET', url: `/api/v1/quests/${id}`, headers: s.auth })).json();
    expect(detail.myAssignment.status).toBe('active');
    // Other users (and anonymous callers) don't see it.
    expect((await list('?featured=true')).items.find((q) => q.id === id)?.myStatus).toBeNull();
  });

  it('hides inactive quests', async () => {
    const id = await questIdBySlug(t.app, 'cloud-watching');
    await t.db.updateTable('quests').set({ is_active: false }).where('id', '=', id).execute();
    expect((await list('?pageSize=50')).total).toBe(16);
    expect((await t.app.inject({ method: 'GET', url: `/api/v1/quests/${id}` })).statusCode).toBe(404);
    await t.db.updateTable('quests').set({ is_active: true }).where('id', '=', id).execute();
  });
});
