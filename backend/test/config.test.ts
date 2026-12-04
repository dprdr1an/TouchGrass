import { generateKeyPairSync } from 'node:crypto';
import { describe, expect, it } from 'vitest';
import { ConfigError, loadConfig, parseDuration } from '../src/config.js';

const ed25519 = () =>
  generateKeyPairSync('ed25519').privateKey.export({ type: 'pkcs8', format: 'pem' }).toString();

describe('parseDuration', () => {
  it.each([
    ['15m', 900],
    ['30d', 2_592_000],
    ['3600s', 3600],
    ['2h', 7200],
  ])('%s -> %i seconds', (input, seconds) => expect(parseDuration(input)).toBe(seconds));

  it.each(['', '15', 'm15', '0m', '-5m', '1w'])('rejects %j', (input) => expect(parseDuration(input)).toBeNull());
});

describe('loadConfig', () => {
  const base = { DATABASE_URL: 'postgres://u:p@localhost:5432/db', JWT_PRIVATE_KEY: ed25519() };

  it('loads a valid development config with safe defaults', () => {
    const c = loadConfig({ ...base });
    expect(c.env).toBe('development');
    expect(c.port).toBe(8080);
    expect(c.jwt.accessTtlSeconds).toBe(900);
    expect(c.jwt.refreshTtlSeconds).toBe(30 * 86400);
    expect(c.jwt.publicKey.asymmetricKeyType).toBe('ed25519');
  });

  it('accepts a PEM stored on one line with literal \\n', () => {
    const c = loadConfig({ ...base, JWT_PRIVATE_KEY: base.JWT_PRIVATE_KEY.trim().replace(/\n/g, '\\n') });
    expect(c.jwt.privateKey.asymmetricKeyType).toBe('ed25519');
  });

  it('reports every problem at once', () => {
    try {
      loadConfig({ PORT: 'abc', ACCESS_TOKEN_TTL: 'soon' });
      expect.unreachable();
    } catch (err) {
      expect(err).toBeInstanceOf(ConfigError);
      const { problems } = err as ConfigError;
      expect(problems.some((p) => p.includes('DATABASE_URL'))).toBe(true);
      expect(problems.some((p) => p.includes('JWT_PRIVATE_KEY'))).toBe(true);
      expect(problems.some((p) => p.includes('PORT'))).toBe(true);
      expect(problems.some((p) => p.includes('ACCESS_TOKEN_TTL'))).toBe(true);
    }
  });

  it('requires issuer and audience in production (no dev defaults)', () => {
    expect(() => loadConfig({ ...base, NODE_ENV: 'production' })).toThrow(/JWT_ISSUER.*\n.*JWT_AUDIENCE/s);
    expect(
      loadConfig({ ...base, NODE_ENV: 'production', JWT_ISSUER: 'tg', JWT_AUDIENCE: 'android' }).env,
    ).toBe('production');
  });

  it('keeps places off by default and requires a server key for Google', () => {
    expect(loadConfig({ ...base }).places).toMatchObject({ provider: 'none', googleApiKey: null, includedTypes: ['park', 'hiking_area', 'national_park', 'campground'] });
    expect(() => loadConfig({ ...base, PLACES_PROVIDER: 'google' })).toThrow(/GOOGLE_PLACES_API_KEY/);
    expect(loadConfig({ ...base, PLACES_PROVIDER: 'google', GOOGLE_PLACES_API_KEY: 'k' }).places.provider).toBe('google');
    expect(() => loadConfig({ ...base, PLACES_PROVIDER: 'mapquest' })).toThrow(/PLACES_PROVIDER/);
  });

  it('configures OpenStreetMap search without any key, with safe Overpass defaults', () => {
    const osm = loadConfig({ ...base, PLACES_PROVIDER: 'osm', OSM_CONTACT: 'owner@touchgrass.test' }).places;
    expect(osm.provider).toBe('osm');
    expect(osm.googleApiKey).toBeNull();
    expect(osm.overpass).toEqual({
      url: 'https://overpass-api.de/api/interpreter',
      contact: 'owner@touchgrass.test',
      cacheTtlSeconds: 3600,
      maxRequestsPerDay: 100,
      timeoutSeconds: 25,
    });
    // The .env.example placeholder counts as "no contact" (search is then reported misconfigured).
    expect(loadConfig({ ...base, PLACES_PROVIDER: 'osm', OSM_CONTACT: 'replace-with-your-email-or-project-url' }).places.overpass.contact).toBeNull();
    expect(loadConfig({ ...base, PLACES_PROVIDER: 'osm' }).places.overpass.contact).toBeNull();
    expect(() => loadConfig({ ...base, PLACES_PROVIDER: 'osm', OVERPASS_URL: 'http://overpass.local/api' })).toThrow(/OVERPASS_URL/);
    expect(() => loadConfig({ ...base, OVERPASS_MAX_REQUESTS_PER_DAY: '0' })).toThrow(/OVERPASS_MAX_REQUESTS_PER_DAY/);
    expect(() => loadConfig({ ...base, OVERPASS_TIMEOUT_SECONDS: '600' })).toThrow(/OVERPASS_TIMEOUT_SECONDS/);
  });

  it('rejects non-Ed25519 signing keys and long-lived access tokens', () => {
    const rsa = generateKeyPairSync('rsa', { modulusLength: 2048 })
      .privateKey.export({ type: 'pkcs8', format: 'pem' })
      .toString();
    expect(() => loadConfig({ ...base, JWT_PRIVATE_KEY: rsa })).toThrow(/Ed25519/);
    expect(() => loadConfig({ ...base, JWT_PRIVATE_KEY: 'garbage' })).toThrow(/not a valid PEM/);
    expect(() => loadConfig({ ...base, ACCESS_TOKEN_TTL: '2h' })).toThrow(/at most 1h/);
  });
});
