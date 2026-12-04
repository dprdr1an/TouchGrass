import { readFileSync } from 'node:fs';
import { Ajv2020 } from 'ajv/dist/2020.js';
import addFormats from 'ajv-formats';
import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { createTestApp, type TestApp } from './helpers/app.js';
import { questIdBySlug, registerUser } from './helpers/users.js';

type OpenApi = {
  paths: Record<string, Record<string, { responses: Record<string, { content?: Record<string, { schema: object }> }> }>>;
  components: object;
};

/**
 * Contract tests: real responses must validate against the OpenAPI document the server
 * publishes. Also checks that the committed openapi.json is up to date.
 */
describe('API contract', () => {
  let t: TestApp;
  let doc: OpenApi;
  const ajv = new Ajv2020({ strict: false, allErrors: true });
  (addFormats as unknown as (a: Ajv2020) => void)(ajv);

  beforeAll(async () => {
    t = await createTestApp();
    doc = t.app.swagger() as unknown as OpenApi;
  });
  afterAll(async () => t.close());

  function expectMatches(path: string, method: string, res: { statusCode: number; json(): unknown; body: string }) {
    const op = doc.paths[path]?.[method];
    expect(op, `${method.toUpperCase()} ${path} is documented`).toBeDefined();
    const response = op!.responses[String(res.statusCode)];
    expect(response, `${method.toUpperCase()} ${path} documents status ${res.statusCode}`).toBeDefined();
    const schema = response!.content?.['application/json']?.schema;
    if (!schema) {
      expect(res.body).toBe('');
      return;
    }
    const validate = ajv.compile({ ...schema, components: doc.components });
    const ok = validate(res.json());
    expect(ok, `${method.toUpperCase()} ${path} ${res.statusCode}: ${ajv.errorsText(validate.errors)}`).toBe(true);
  }

  it('committed openapi.json matches the live route schemas (run `npm run openapi` if this fails)', () => {
    const committed = JSON.parse(readFileSync('openapi.json', 'utf8'));
    expect(committed).toEqual(JSON.parse(JSON.stringify(doc)));
  });

  it('every documented operation returns documented shapes across the full flow', async () => {
    const inject = (method: string, url: string, opts: { payload?: object; headers?: Record<string, string> } = {}) =>
      t.app.inject({ method: method as 'GET', url, ...opts });

    expectMatches('/health', 'get', await inject('GET', '/health'));
    expectMatches('/health/live', 'get', await inject('GET', '/health/live'));

    const reg = await inject('POST', '/api/v1/auth/register', {
      payload: { firstName: 'Contract', email: 'contract@example.com', password: 'longenough1', timezone: 'Asia/Manila' },
    });
    expectMatches('/api/v1/auth/register', 'post', reg);
    expectMatches('/api/v1/auth/register', 'post', await inject('POST', '/api/v1/auth/register', { payload: { firstName: 'x' } }));
    expectMatches('/api/v1/auth/register', 'post', await inject('POST', '/api/v1/auth/register', {
      payload: { firstName: 'Contract', email: 'contract@example.com', password: 'longenough1', timezone: 'UTC' },
    }));

    const login = await inject('POST', '/api/v1/auth/login', { payload: { email: 'contract@example.com', password: 'longenough1' } });
    expectMatches('/api/v1/auth/login', 'post', login);
    expectMatches('/api/v1/auth/login', 'post', await inject('POST', '/api/v1/auth/login', { payload: { email: 'contract@example.com', password: 'wrong-one' } }));

    const refreshed = await inject('POST', '/api/v1/auth/refresh', { payload: { refreshToken: login.json().tokens.refreshToken } });
    expectMatches('/api/v1/auth/refresh', 'post', refreshed);
    const headers = { authorization: `Bearer ${refreshed.json().tokens.accessToken}` };

    expectMatches('/api/v1/me', 'get', await inject('GET', '/api/v1/me', { headers }));
    expectMatches('/api/v1/me', 'get', await inject('GET', '/api/v1/me'));
    expectMatches('/api/v1/me', 'patch', await inject('PATCH', '/api/v1/me', { headers, payload: { lastName: 'Test' } }));

    expectMatches('/api/v1/quests', 'get', await inject('GET', '/api/v1/quests?category=Outdoors', { headers }));
    expectMatches('/api/v1/quests', 'get', await inject('GET', '/api/v1/quests?pageSize=500'));
    const questId = await questIdBySlug(t.app, 'golden-hour-walk');
    expectMatches('/api/v1/quests/{questId}', 'get', await inject('GET', `/api/v1/quests/${questId}`, { headers }));
    expectMatches('/api/v1/quests/{questId}', 'get', await inject('GET', '/api/v1/quests/00000000-0000-4000-8000-000000000000'));

    const accepted = await inject('POST', '/api/v1/me/quests', { headers, payload: { questId } });
    expectMatches('/api/v1/me/quests', 'post', accepted);
    expectMatches('/api/v1/me/quests', 'post', await inject('POST', '/api/v1/me/quests', { headers, payload: { questId } }));
    expectMatches('/api/v1/quests/{questId}', 'get', await inject('GET', `/api/v1/quests/${questId}`, { headers }));
    expectMatches('/api/v1/me/quests', 'get', await inject('GET', '/api/v1/me/quests?status=active', { headers }));

    const checkInUrl = `/api/v1/me/quests/${accepted.json().id}/check-in`;
    expectMatches('/api/v1/me/quests/{userQuestId}/check-in', 'post', await inject('POST', checkInUrl, { headers }));
    expectMatches('/api/v1/me/quests/{userQuestId}/check-in', 'post', await inject('POST', checkInUrl, { headers }));
    expectMatches('/api/v1/me/quests/{userQuestId}/check-in', 'post',
      await inject('POST', '/api/v1/me/quests/00000000-0000-4000-8000-000000000000/check-in', { headers }));
    expectMatches('/api/v1/me/quests', 'get', await inject('GET', '/api/v1/me/quests?status=completed', { headers }));

    expectMatches('/api/v1/me/achievements', 'get', await inject('GET', '/api/v1/me/achievements', { headers }));
    expectMatches('/api/v1/me/notifications', 'get', await inject('GET', '/api/v1/me/notifications', { headers }));
    expectMatches('/api/v1/me/notifications/read', 'patch', await inject('PATCH', '/api/v1/me/notifications/read', { headers, payload: {} }));
    expectMatches('/api/v1/me/activity', 'get', await inject('GET', '/api/v1/me/activity', { headers }));

    // Progress, sessions, challenges, places
    expectMatches('/api/v1/me/progress', 'get', await inject('GET', '/api/v1/me/progress?period=week', { headers }));
    expectMatches('/api/v1/me/progress', 'get', await inject('GET', '/api/v1/me/progress?date=nope', { headers }));
    const started = await inject('POST', '/api/v1/me/outdoor-sessions', { headers });
    expectMatches('/api/v1/me/outdoor-sessions', 'post', started);
    expectMatches('/api/v1/me/outdoor-sessions', 'post', await inject('POST', '/api/v1/me/outdoor-sessions', { headers }));
    expectMatches('/api/v1/me/progress', 'get', await inject('GET', '/api/v1/me/progress', { headers }));
    expectMatches('/api/v1/me/outdoor-sessions/{sessionId}/finish', 'post',
      await inject('POST', `/api/v1/me/outdoor-sessions/${started.json().id}/finish`, { headers }));
    expectMatches('/api/v1/me/outdoor-sessions/{sessionId}/finish', 'post',
      await inject('POST', '/api/v1/me/outdoor-sessions/00000000-0000-4000-8000-000000000000/finish', { headers }));
    expectMatches('/api/v1/me/outdoor-sessions', 'get', await inject('GET', '/api/v1/me/outdoor-sessions', { headers }));
    const challenges = await inject('GET', '/api/v1/challenges?status=active', { headers });
    expectMatches('/api/v1/challenges', 'get', challenges);
    expectMatches('/api/v1/challenges', 'get', await inject('GET', '/api/v1/challenges?status=upcoming'));
    const challengeId = challenges.json().items[0].id;
    expectMatches('/api/v1/challenges/{challengeId}/join', 'post', await inject('POST', `/api/v1/challenges/${challengeId}/join`, { headers }));
    expectMatches('/api/v1/challenges/{challengeId}/join', 'post', await inject('POST', `/api/v1/challenges/${challengeId}/join`, { headers }));
    expectMatches('/api/v1/challenges/{challengeId}', 'get', await inject('GET', `/api/v1/challenges/${challengeId}`, { headers }));
    expectMatches('/api/v1/challenges/{challengeId}', 'get', await inject('GET', '/api/v1/challenges/00000000-0000-4000-8000-000000000000'));
    expectMatches('/api/v1/me/challenges', 'get', await inject('GET', '/api/v1/me/challenges', { headers }));
    expectMatches('/api/v1/challenges/{challengeId}/join', 'delete', await inject('DELETE', `/api/v1/challenges/${challengeId}/join`, { headers }));
    expectMatches('/api/v1/places/nearby', 'get', await inject('GET', '/api/v1/places/nearby?lat=14.6&lng=121', { headers }));
    expectMatches('/api/v1/places/search', 'get', await inject('GET', '/api/v1/places/search?q=park', { headers }));
    expectMatches('/api/v1/places/area', 'get', await inject('GET', '/api/v1/places/area?south=14.5&west=120.9&north=14.6&east=121', { headers }));
    expectMatches('/api/v1/places/status', 'get', await inject('GET', '/api/v1/places/status', { headers }));

    expectMatches('/api/v1/auth/logout', 'post', await inject('POST', '/api/v1/auth/logout', { headers, payload: { refreshToken: refreshed.json().tokens.refreshToken } }));

    const other = await registerUser(t.app);
    expectMatches('/api/v1/me', 'delete', await inject('DELETE', '/api/v1/me', { headers: other.auth, payload: { password: 'wrong-password' } }));
    expectMatches('/api/v1/me', 'delete', await inject('DELETE', '/api/v1/me', { headers: other.auth, payload: { password: other.password } }));
  });
});
