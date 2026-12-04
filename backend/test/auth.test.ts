import { generateKeyPairSync } from 'node:crypto';
import { Writable } from 'node:stream';
import { SignJWT } from 'jose';
import pino from 'pino';
import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { REDACT_PATHS } from '../src/app.js';
import { createTestApp, type TestApp } from './helpers/app.js';
import { registerUser } from './helpers/users.js';

describe('auth and profile', () => {
  let t: TestApp;
  beforeAll(async () => {
    t = await createTestApp({ seed: false });
  });
  afterAll(async () => t.close());

  const post = (url: string, payload: unknown, headers: Record<string, string> = {}) =>
    t.app.inject({ method: 'POST', url, payload: payload as object, headers });

  describe('register', () => {
    it('creates an account, normalises the email, hashes the password and returns a safe user', async () => {
      const res = await post('/api/v1/auth/register', {
        firstName: '  Alex  ', email: '  Alex.Morgan@Example.COM ', password: 'longenough1', timezone: 'Asia/Manila',
      });
      // " Alex.Morgan@Example.COM " fails the email format check before trimming, by design;
      // clients trim first. Re-send trimmed:
      expect(res.statusCode).toBe(400);
      const ok = await post('/api/v1/auth/register', {
        firstName: '  Alex  ', email: 'Alex.Morgan@Example.COM', password: 'longenough1', timezone: 'Asia/Manila',
      });
      expect(ok.statusCode).toBe(201);
      const body = ok.json();
      expect(body.user).toMatchObject({ email: 'alex.morgan@example.com', firstName: 'Alex', lastName: null, timezone: 'Asia/Manila' });
      expect(body.user).not.toHaveProperty('passwordHash');
      expect(JSON.stringify(body)).not.toContain('argon2');
      expect(body.tokens.tokenType).toBe('Bearer');

      const row = await t.db.selectFrom('users').selectAll().where('email', '=', 'alex.morgan@example.com').executeTakeFirstOrThrow();
      expect(row.password_hash).toMatch(/^\$argon2id\$/);
      const welcome = await t.db.selectFrom('notifications').selectAll().where('user_id', '=', row.id).execute();
      expect(welcome.map((n) => n.type)).toEqual(['welcome']);
    });

    it('rejects a duplicate email regardless of case', async () => {
      await registerUser(t.app, { email: 'dupe@example.com' });
      const res = await post('/api/v1/auth/register', { firstName: 'X', email: 'DUPE@example.com', password: 'longenough1', timezone: 'UTC' });
      expect(res.statusCode).toBe(409);
      expect(res.json().error.code).toBe('EMAIL_TAKEN');
    });

    it.each([
      [{ firstName: 'A', email: 'not-an-email', password: 'longenough1', timezone: 'UTC' }, 'email'],
      [{ firstName: 'A', email: 'a1@example.com', password: 'short', timezone: 'UTC' }, 'password'],
      [{ firstName: 'A', email: 'a2@example.com', password: 'longenough1', timezone: 'Mars/Olympus' }, 'timezone'],
      [{ email: 'a3@example.com', password: 'longenough1', timezone: 'UTC' }, 'firstName'],
      [{ firstName: '   ', email: 'a4@example.com', password: 'longenough1', timezone: 'UTC' }, 'firstName'],
    ])('validates input (%#: %s)', async (payload, field) => {
      const res = await post('/api/v1/auth/register', payload);
      expect(res.statusCode).toBe(400);
      const body = res.json();
      expect(body.error.code).toBe('VALIDATION_ERROR');
      expect(body.error.details.map((d: { field: string }) => d.field)).toContain(field);
    });
  });

  describe('login', () => {
    it('signs in with correct credentials (email case-insensitive)', async () => {
      const s = await registerUser(t.app, { email: 'login@example.com' });
      const res = await post('/api/v1/auth/login', { email: 'LOGIN@example.com', password: s.password });
      expect(res.statusCode).toBe(200);
      expect(res.json().user.id).toBe(s.userId);
    });

    it('uses one generic message for wrong password and unknown email', async () => {
      const s = await registerUser(t.app);
      const wrong = await post('/api/v1/auth/login', { email: s.email, password: 'nope-nope-nope' });
      const unknown = await post('/api/v1/auth/login', { email: 'ghost@example.com', password: 'nope-nope-nope' });
      expect(wrong.statusCode).toBe(401);
      expect(unknown.statusCode).toBe(401);
      expect(wrong.json().error).toEqual(unknown.json().error);
      expect(wrong.json().error.code).toBe('INVALID_CREDENTIALS');
    });

    it('throttles an account after repeated failures, even with the right password', async () => {
      const s = await registerUser(t.app);
      for (let i = 0; i < 10; i++) await post('/api/v1/auth/login', { email: s.email, password: 'wrong-password' });
      const res = await post('/api/v1/auth/login', { email: s.email, password: s.password });
      expect(res.statusCode).toBe(429);
      expect(res.json().error.code).toBe('RATE_LIMITED');
    });
  });

  describe('access tokens', () => {
    it('protects /me', async () => {
      expect((await t.app.inject({ method: 'GET', url: '/api/v1/me' })).statusCode).toBe(401);
      const bad = await t.app.inject({ method: 'GET', url: '/api/v1/me', headers: { authorization: 'Bearer abc.def.ghi' } });
      expect(bad.statusCode).toBe(401);
      expect(bad.json().error.code).toBe('UNAUTHORIZED');
    });

    it('returns the profile with server-derived stats for a new user', async () => {
      const s = await registerUser(t.app, { firstName: 'Robin' });
      const res = await t.app.inject({ method: 'GET', url: '/api/v1/me', headers: s.auth });
      expect(res.statusCode).toBe(200);
      expect(res.json()).toMatchObject({
        id: s.userId,
        firstName: 'Robin',
        stats: { totalXp: 0, level: 1, levelTitle: 'Explorer', xpIntoLevel: 0, xpPerLevel: 1000, streakDays: 0, questsCompleted: 0, offlineHours: 0 },
      });
    });

    it('rejects tokens signed by another key and expired tokens', async () => {
      const s = await registerUser(t.app);
      const foreignKey = generateKeyPairSync('ed25519').privateKey;
      const forged = await new SignJWT({})
        .setProtectedHeader({ alg: 'EdDSA', typ: 'at+jwt' })
        .setSubject(s.userId).setIssuer(t.config.jwt.issuer).setAudience(t.config.jwt.audience)
        .setIssuedAt().setExpirationTime('10m').sign(foreignKey);
      const forgedRes = await t.app.inject({ method: 'GET', url: '/api/v1/me', headers: { authorization: `Bearer ${forged}` } });
      expect(forgedRes.statusCode).toBe(401);

      const start = t.clock.now;
      t.clock.now = new Date(start.getTime() + 16 * 60_000);
      try {
        expect((await t.app.inject({ method: 'GET', url: '/api/v1/me', headers: s.auth })).statusCode).toBe(401);
      } finally {
        t.clock.now = start;
      }
    });
  });

  describe('refresh tokens', () => {
    it('rotates, and treats reuse of a rotated token as theft (revokes the family)', async () => {
      const s = await registerUser(t.app);
      const first = await post('/api/v1/auth/refresh', { refreshToken: s.refreshToken });
      expect(first.statusCode).toBe(200);
      const rotated = first.json().tokens.refreshToken;
      expect(rotated).not.toBe(s.refreshToken);

      const reuse = await post('/api/v1/auth/refresh', { refreshToken: s.refreshToken });
      expect(reuse.statusCode).toBe(401);
      // The legitimate newest token is now revoked too.
      expect((await post('/api/v1/auth/refresh', { refreshToken: rotated })).statusCode).toBe(401);
    });

    it('expires refresh tokens after their lifetime', async () => {
      const s = await registerUser(t.app);
      const start = t.clock.now;
      t.clock.now = new Date(start.getTime() + 31 * 86_400_000);
      try {
        expect((await post('/api/v1/auth/refresh', { refreshToken: s.refreshToken })).statusCode).toBe(401);
      } finally {
        t.clock.now = start;
      }
    });

    it('stores only hashes of refresh tokens', async () => {
      const s = await registerUser(t.app);
      const rows = await t.db.selectFrom('refresh_tokens').select('token_hash').where('user_id', '=', s.userId).execute();
      expect(rows).toHaveLength(1);
      expect(rows[0]!.token_hash).toMatch(/^[0-9a-f]{64}$/);
      expect(rows[0]!.token_hash).not.toBe(s.refreshToken);
    });
  });

  describe('logout', () => {
    it('revokes the session and is idempotent', async () => {
      const s = await registerUser(t.app);
      const out = await post('/api/v1/auth/logout', { refreshToken: s.refreshToken }, s.auth);
      expect(out.statusCode).toBe(204);
      expect((await post('/api/v1/auth/refresh', { refreshToken: s.refreshToken })).statusCode).toBe(401);
      expect((await post('/api/v1/auth/logout', { refreshToken: s.refreshToken }, s.auth)).statusCode).toBe(204);
    });

    it("cannot revoke another user's session", async () => {
      const a = await registerUser(t.app);
      const b = await registerUser(t.app);
      await post('/api/v1/auth/logout', { refreshToken: a.refreshToken }, b.auth);
      expect((await post('/api/v1/auth/refresh', { refreshToken: a.refreshToken })).statusCode).toBe(200);
    });
  });

  describe('PATCH /me', () => {
    it('updates only allowed fields and ignores everything else', async () => {
      const s = await registerUser(t.app);
      const res = await t.app.inject({
        method: 'PATCH', url: '/api/v1/me', headers: s.auth,
        payload: { firstName: 'Jordan', lastName: 'Reyes', timezone: 'Europe/London', email: 'hijack@example.com', id: 'x' },
      });
      expect(res.statusCode).toBe(200);
      expect(res.json()).toMatchObject({ firstName: 'Jordan', lastName: 'Reyes', timezone: 'Europe/London', email: s.email });
    });

    it('rejects empty and invalid updates', async () => {
      const s = await registerUser(t.app);
      const empty = await t.app.inject({ method: 'PATCH', url: '/api/v1/me', headers: s.auth, payload: { email: 'x@example.com' } });
      expect(empty.statusCode).toBe(400);
      const tz = await t.app.inject({ method: 'PATCH', url: '/api/v1/me', headers: s.auth, payload: { timezone: 'Nowhere/Land' } });
      expect(tz.statusCode).toBe(400);
    });
  });

  describe('DELETE /me', () => {
    it('requires the password, then deletes the account and invalidates its tokens', async () => {
      const s = await registerUser(t.app, { email: 'leaving@example.com' });
      const wrong = await t.app.inject({ method: 'DELETE', url: '/api/v1/me', headers: s.auth, payload: { password: 'not-it-at-all' } });
      expect(wrong.statusCode).toBe(403);

      const ok = await t.app.inject({ method: 'DELETE', url: '/api/v1/me', headers: s.auth, payload: { password: s.password } });
      expect(ok.statusCode).toBe(204);
      expect((await t.app.inject({ method: 'GET', url: '/api/v1/me', headers: s.auth })).statusCode).toBe(401);
      expect((await post('/api/v1/auth/refresh', { refreshToken: s.refreshToken })).statusCode).toBe(401);
      expect(await t.db.selectFrom('notifications').selectAll().where('user_id', '=', s.userId).execute()).toEqual([]);
      // The email is free again.
      await registerUser(t.app, { email: 'leaving@example.com' });
    });
  });

  it('rejects oversized bodies with the error envelope', async () => {
    const res = await post('/api/v1/auth/login', { email: 'a@example.com', password: 'x'.repeat(20_000) });
    expect(res.statusCode).toBe(413);
    expect(res.json().error.code).toBe('PAYLOAD_TOO_LARGE');
  });
});

describe('per-IP rate limit on auth routes', () => {
  let t: TestApp;
  beforeAll(async () => {
    t = await createTestApp({ seed: false, env: { AUTH_RATE_LIMIT_PER_MINUTE: '3' } });
  });
  afterAll(async () => t.close());

  it('returns 429 with the error envelope after the limit', async () => {
    const codes: number[] = [];
    for (let i = 0; i < 4; i++) {
      const res = await t.app.inject({ method: 'POST', url: '/api/v1/auth/login', payload: { email: `x${i}@example.com`, password: 'whatever1' } });
      codes.push(res.statusCode);
      if (res.statusCode === 429) expect(res.json().error.code).toBe('RATE_LIMITED');
    }
    expect(codes).toEqual([401, 401, 401, 429]);
  });
});

describe('log redaction', () => {
  it('never writes passwords, tokens, emails or auth headers', () => {
    const lines: string[] = [];
    const stream = new Writable({ write(chunk, _enc, cb) { lines.push(chunk.toString()); cb(); } });
    const log = pino({ redact: { paths: REDACT_PATHS, censor: '[redacted]' } }, stream);
    log.info({ body: { email: 'a@b.com', password: 'hunter22', refreshToken: 'rt', accessToken: 'at' }, req: { headers: { authorization: 'Bearer x' } } });
    const out = lines.join('');
    for (const secret of ['a@b.com', 'hunter22', '"rt"', '"at"', 'Bearer x']) expect(out).not.toContain(secret);
  });
});
