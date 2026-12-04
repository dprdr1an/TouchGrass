import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { createTestApp, type TestApp } from './helpers/app.js';
import { questIdBySlug } from './helpers/users.js';

/**
 * Cross-stack contract: the Android unit tests parse REAL responses captured here
 * (app/src/test/resources/api/*.json).
 * - `EXPORT_ANDROID_FIXTURES=1 npx vitest run test/android-fixtures.test.ts` rewrites them.
 * - Otherwise this test fails if the API's response *shape* drifts from the committed fixtures.
 */
const FIXTURE_DIR = join(__dirname, '..', '..', 'app', 'src', 'test', 'resources', 'api');
const EXPORT = process.env.EXPORT_ANDROID_FIXTURES === '1';

/** Shape = keys and value types, recursively (values like ids and timestamps vary per run). */
function shape(value: unknown): unknown {
  // Arrays: the set of distinct item shapes (order-independent).
  if (Array.isArray(value)) return [...new Set(value.map((v) => JSON.stringify(shape(v))))].sort();
  if (value === null) return 'null';
  if (typeof value === 'object') {
    return Object.fromEntries(Object.keys(value as object).sort().map((k) => [k, shape((value as Record<string, unknown>)[k])]));
  }
  return typeof value;
}

describe('Android API fixtures', () => {
  let t: TestApp;
  const captured: Record<string, unknown> = {};

  beforeAll(async () => {
    // Places use a fake provider: fixtures must never contain real provider data.
    const fakePlaces = {
      name: 'fake',
      enabled: true,
      unavailableReason: null,
      attribution: '© OpenStreetMap contributors',
      attributionUrl: 'https://www.openstreetmap.org/copyright',
      requiresArea: true,
      nearby: async () => [{ id: 'fixture-place-1', name: 'Sample Park (fixture)', address: '1 Example Rd', lat: 14.6, lng: 121.0, types: ['park'], mapsUrl: null }],
      search: async () => [],
      area: async () => [
        { id: 'osm:way/1001', name: 'Sample Garden (fixture)', address: null, lat: 14.58, lng: 120.98, types: ['garden'], mapsUrl: 'https://www.openstreetmap.org/way/1001' },
      ],
    };
    t = await createTestApp({ now: new Date('2026-03-02T02:00:00Z'), placesProvider: fakePlaces });
    const inject = (method: string, url: string, payload?: object, headers?: Record<string, string>) =>
      t.app.inject({ method: method as 'GET', url, payload, headers });

    const reg = await inject('POST', '/api/v1/auth/register', { firstName: 'Alex', email: 'alex@example.com', password: 'longenough1', timezone: 'Asia/Manila' });
    captured['auth_register'] = reg.json();
    const headers = { authorization: `Bearer ${reg.json().tokens.accessToken}` };
    const questId = await questIdBySlug(t.app, 'golden-hour-walk');

    captured['quests_list'] = (await inject('GET', '/api/v1/quests?category=Outdoors&pageSize=3', undefined, headers)).json();

    captured['quests_all'] = (await inject('GET', '/api/v1/quests?pageSize=50', undefined, headers)).json();
    const accepted = await inject('POST', '/api/v1/me/quests', { questId }, headers);
    captured['me_quests_accept'] = accepted.json();
    captured['quest_detail'] = (await inject('GET', `/api/v1/quests/${questId}`, undefined, headers)).json();
    captured['me_quests_active'] = (await inject('GET', '/api/v1/me/quests?status=active', undefined, headers)).json();
    captured['check_in'] = (await inject('POST', `/api/v1/me/quests/${accepted.json().id}/check-in`, undefined, headers)).json();
    captured['me_quests_completed'] = (await inject('GET', '/api/v1/me/quests?status=completed', undefined, headers)).json();
    captured['me'] = (await inject('GET', '/api/v1/me', undefined, headers)).json();
    captured['me_achievements'] = (await inject('GET', '/api/v1/me/achievements', undefined, headers)).json();
    captured['me_notifications'] = (await inject('GET', '/api/v1/me/notifications', undefined, headers)).json();
    captured['me_notifications_read'] = (await inject('PATCH', '/api/v1/me/notifications/read', {}, headers)).json();
    captured['me_activity'] = (await inject('GET', '/api/v1/me/activity', undefined, headers)).json();
    captured['me_progress_empty'] = (await inject('GET', '/api/v1/me/progress?date=2026-02-23', undefined, headers)).json();
    const started = await inject('POST', '/api/v1/me/outdoor-sessions', undefined, headers);
    captured['outdoor_session_started'] = started.json();
    t.clock.now = new Date('2026-03-02T02:10:00Z'); // 10-minute session (token still valid)
    captured['outdoor_session_finished'] = (await inject('POST', `/api/v1/me/outdoor-sessions/${started.json().id}/finish`, undefined, headers)).json();
    await inject('POST', '/api/v1/me/outdoor-sessions', undefined, headers); // leave one running
    captured['me_progress'] = (await inject('GET', '/api/v1/me/progress', undefined, headers)).json();
    captured['outdoor_sessions'] = (await inject('GET', '/api/v1/me/outdoor-sessions', undefined, headers)).json();
    const challenges = await inject('GET', '/api/v1/challenges?status=active', undefined, headers);
    const trail = challenges.json().items.find((c: { slug: string }) => c.slug === 'trail-explorer');
    captured['challenge_join'] = (await inject('POST', `/api/v1/challenges/${trail.id}/join`, undefined, headers)).json();
    captured['challenges_active'] = (await inject('GET', '/api/v1/challenges?status=active', undefined, headers)).json();
    captured['me_challenges'] = (await inject('GET', '/api/v1/me/challenges', undefined, headers)).json();
    captured['places_nearby'] = (await inject('GET', '/api/v1/places/nearby?lat=14.6&lng=121', undefined, headers)).json();
    captured['places_status'] = (await inject('GET', '/api/v1/places/status', undefined, headers)).json();
    captured['places_area'] = (await inject('GET', '/api/v1/places/area?south=14.55&west=120.95&north=14.6&east=121.0', undefined, headers)).json();
    captured['error_validation'] = (await inject('POST', '/api/v1/auth/register', { firstName: 'A', email: 'nope', password: 'short', timezone: 'UTC' })).json();
    captured['error_unauthorized'] = (await inject('GET', '/api/v1/me')).json();
  });
  afterAll(async () => t.close());

  it('match the live API shape (or are rewritten with EXPORT_ANDROID_FIXTURES=1)', () => {
    if (EXPORT) mkdirSync(FIXTURE_DIR, { recursive: true });
    for (const [name, body] of Object.entries(captured)) {
      const file = join(FIXTURE_DIR, `${name}.json`);
      if (EXPORT) {
        writeFileSync(file, JSON.stringify(body, null, 2) + '\n');
        continue;
      }
      expect(existsSync(file), `${file} missing: run with EXPORT_ANDROID_FIXTURES=1`).toBe(true);
      const committed = JSON.parse(readFileSync(file, 'utf8'));
      expect(shape(body), `${name}.json shape drifted from the API`).toEqual(shape(committed));
    }
  });
});
