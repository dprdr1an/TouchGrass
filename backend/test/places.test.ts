import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { loggableUrl } from '../src/app.js';
import { GooglePlacesProvider } from '../src/places/google.js';
import { createPlacesProvider, looksLikeGoogleApiKey } from '../src/places/index.js';
import { OverpassPlacesProvider } from '../src/places/overpass.js';
import { PlacesConfigError, PlacesUpstreamError, type AreaQuery, type NearbyQuery, type Place, type PlacesProvider, type TextQuery } from '../src/places/provider.js';
import { createTestApp, type TestApp } from './helpers/app.js';
import { registerUser, type Session } from './helpers/users.js';

const PARK: Place = { id: 'ChIJpark', name: 'Riverside Park', address: '1 River Rd', lat: 14.6, lng: 121.0, types: ['park'], mapsUrl: 'https://maps.google.com/?cid=1' };

class FakeProvider implements PlacesProvider {
  readonly name = 'fake';
  readonly enabled = true;
  readonly unavailableReason = null;
  readonly attribution = 'Fake Maps';
  readonly attributionUrl = null;
  readonly requiresArea = false;
  nearbyCalls: NearbyQuery[] = [];
  searchCalls: TextQuery[] = [];
  areaCalls: AreaQuery[] = [];
  fail: 'upstream' | 'config' | 'empty' | false = false;
  private result(): Place[] {
    if (this.fail === 'upstream') throw new PlacesUpstreamError(500);
    if (this.fail === 'config') throw new PlacesConfigError(403);
    return this.fail === 'empty' ? [] : [PARK];
  }
  async nearby(q: NearbyQuery) {
    this.nearbyCalls.push(q);
    return this.result();
  }
  async search(q: TextQuery) {
    this.searchCalls.push(q);
    return this.result();
  }
  async area(q: AreaQuery) {
    this.areaCalls.push(q);
    return this.result();
  }
}

describe('places endpoints', () => {
  describe('with no provider configured (default)', () => {
    let t: TestApp;
    let s: Session;
    beforeAll(async () => {
      t = await createTestApp({ seed: false });
      s = await registerUser(t.app);
    });
    afterAll(async () => t.close());

    it('answers 503 PLACES_DISABLED so the app can show its manual fallback', async () => {
      const res = await t.app.inject({ method: 'GET', url: '/api/v1/places/nearby?lat=14.6&lng=121', headers: s.auth });
      expect(res.statusCode).toBe(503);
      expect(res.json().error.code).toBe('PLACES_DISABLED');
      const search = await t.app.inject({ method: 'GET', url: '/api/v1/places/search?q=park', headers: s.auth });
      expect(search.json().error.code).toBe('PLACES_DISABLED');
    });

    it('reports itself disabled on /places/status (so the app never asks for location)', async () => {
      const res = await t.app.inject({ method: 'GET', url: '/api/v1/places/status', headers: s.auth });
      expect(res.statusCode).toBe(200);
      expect(res.json()).toEqual({ enabled: false, provider: 'none', attribution: '', attributionUrl: null, requiresArea: false, reason: 'disabled' });
      expect((await t.app.inject({ method: 'GET', url: '/api/v1/places/status' })).statusCode).toBe(401);
    });
  });

  describe('with Google selected but a placeholder key', () => {
    let t: TestApp;
    let s: Session;
    beforeAll(async () => {
      t = await createTestApp({ seed: false, env: { PLACES_PROVIDER: 'google', GOOGLE_PLACES_API_KEY: 'your-key-here' } });
      s = await registerUser(t.app);
    });
    afterAll(async () => t.close());

    it('reports "misconfigured" on /places/status without calling Google', async () => {
      const res = await t.app.inject({ method: 'GET', url: '/api/v1/places/status', headers: s.auth });
      expect(res.json()).toEqual({ enabled: false, provider: 'google', attribution: '', attributionUrl: null, requiresArea: false, reason: 'misconfigured' });
    });

    it('answers 503 PLACES_MISCONFIGURED for searches (never a request to Google)', async () => {
      for (const url of ['/api/v1/places/search?q=park', '/api/v1/places/nearby?lat=14.6&lng=121']) {
        const res = await t.app.inject({ method: 'GET', url, headers: s.auth });
        expect(res.statusCode).toBe(503);
        expect(res.json().error.code).toBe('PLACES_MISCONFIGURED');
      }
    });
  });

  describe('with a provider', () => {
    let t: TestApp;
    let s: Session;
    const fake = new FakeProvider();
    beforeAll(async () => {
      t = await createTestApp({ seed: false, placesProvider: fake, env: { PLACES_RATE_LIMIT_PER_MINUTE: '5' } });
      s = await registerUser(t.app);
    });
    afterAll(async () => t.close());

    it('returns normalised places with the attribution to display, uncached', async () => {
      const res = await t.app.inject({ method: 'GET', url: '/api/v1/places/nearby?lat=14.6&lng=121&radius=2000', headers: s.auth });
      expect(res.statusCode).toBe(200);
      expect(res.json()).toEqual({ provider: 'fake', attribution: 'Fake Maps', attributionUrl: null, items: [PARK] });
      expect(res.headers['cache-control']).toBe('no-store');
      expect(fake.nearbyCalls.at(-1)).toEqual({ lat: 14.6, lng: 121, radiusMeters: 2000, maxResults: 20 });
    });

    it('supports manual text search with an optional location bias', async () => {
      await t.app.inject({ method: 'GET', url: '/api/v1/places/search?q=%20botanical%20garden%20', headers: s.auth });
      expect(fake.searchCalls.at(-1)).toEqual({ query: 'botanical garden', maxResults: 20 });
      await t.app.inject({ method: 'GET', url: '/api/v1/places/search?q=park&lat=14.6&lng=121', headers: s.auth });
      expect(fake.searchCalls.at(-1)).toMatchObject({ query: 'park', lat: 14.6, lng: 121, radiusMeters: 20000 });
    });

    it('validates coordinates and requires sign-in', async () => {
      expect((await t.app.inject({ method: 'GET', url: '/api/v1/places/nearby?lat=95&lng=0', headers: s.auth })).statusCode).toBe(400);
      expect((await t.app.inject({ method: 'GET', url: '/api/v1/places/search?q=a', headers: s.auth })).statusCode).toBe(400);
      expect((await t.app.inject({ method: 'GET', url: '/api/v1/places/nearby?lat=1&lng=1' })).statusCode).toBe(401);
    });

    it('searches the visible map area, validating the box', async () => {
      const ok = await t.app.inject({ method: 'GET', url: '/api/v1/places/area?south=14.55&west=120.95&north=14.6&east=121.0&q=park', headers: s.auth });
      expect(ok.statusCode).toBe(200);
      expect(fake.areaCalls.at(-1)).toEqual({ south: 14.55, west: 120.95, north: 14.6, east: 121.0, query: 'park', maxResults: 30 });
      const flipped = await t.app.inject({ method: 'GET', url: '/api/v1/places/area?south=14.6&west=120.95&north=14.55&east=121.0', headers: s.auth });
      expect(flipped.statusCode).toBe(400);
      expect((await t.app.inject({ method: 'GET', url: '/api/v1/places/area?south=1&west=1&north=2&east=2' })).statusCode).toBe(401);
    });

    it('reports itself enabled on /places/status', async () => {
      const res = await t.app.inject({ method: 'GET', url: '/api/v1/places/status', headers: s.auth });
      expect(res.json()).toEqual({ enabled: true, provider: 'fake', attribution: 'Fake Maps', attributionUrl: null, requiresArea: false, reason: null });
    });

    it('returns an empty list (not an error) when nothing matches', async () => {
      fake.fail = 'empty';
      try {
        const res = await t.app.inject({ method: 'GET', url: '/api/v1/places/search?q=nowhere', headers: s.auth });
        expect(res.statusCode).toBe(200);
        expect(res.json().items).toEqual([]);
      } finally {
        fake.fail = false;
      }
    });

    it('maps a rejected key/project to 503 PLACES_MISCONFIGURED (distinct from upstream outages)', async () => {
      fake.fail = 'config';
      try {
        const res = await t.app.inject({ method: 'GET', url: '/api/v1/places/search?q=park', headers: s.auth });
        expect(res.statusCode).toBe(503);
        expect(res.json().error.code).toBe('PLACES_MISCONFIGURED');
      } finally {
        fake.fail = false;
      }
    });

    it('maps provider failures to 502 without leaking details', async () => {
      fake.fail = 'upstream';
      try {
        const res = await t.app.inject({ method: 'GET', url: '/api/v1/places/nearby?lat=14.6&lng=121', headers: s.auth });
        expect(res.statusCode).toBe(502);
        expect(res.json().error.code).toBe('PLACES_UPSTREAM_ERROR');
      } finally {
        fake.fail = false;
      }
    });

    it('rate-limits searches per user', async () => {
      const user = await registerUser(t.app);
      const codes: number[] = [];
      for (let i = 0; i < 6; i++) {
        codes.push((await t.app.inject({ method: 'GET', url: '/api/v1/places/search?q=park', headers: user.auth })).statusCode);
      }
      expect(codes.slice(0, 5).every((c) => c === 200)).toBe(true);
      expect(codes[5]).toBe(429);
    });
  });

  it('keeps location and search text out of request logs', () => {
    expect(loggableUrl('/api/v1/places/nearby?lat=14.6&lng=121')).toBe('/api/v1/places/nearby');
    expect(loggableUrl('/api/v1/places/search?q=my%20house')).toBe('/api/v1/places/search');
    expect(loggableUrl('/api/v1/quests?category=Outdoors')).toBe('/api/v1/quests?category=Outdoors');
  });
});

describe('GooglePlacesProvider (no network)', () => {
  const calls: Array<{ url: string; init: RequestInit }> = [];
  const fakeFetch = (status: number, body: unknown) =>
    (async (url: string | URL | Request, init?: RequestInit) => {
      calls.push({ url: String(url), init: init! });
      return new Response(JSON.stringify(body), { status, headers: { 'content-type': 'application/json' } });
    }) as typeof fetch;

  it('calls Places API (New) with the server key, a minimal field mask and the configured types', async () => {
    const g = new GooglePlacesProvider('server-key', ['park', 'hiking_area'], fakeFetch(200, {
      places: [
        { id: 'p1', displayName: { text: 'Riverside Park' }, formattedAddress: '1 River Rd', location: { latitude: 14.6, longitude: 121 }, types: ['park'], googleMapsUri: 'https://maps.google.com/?cid=1' },
        { id: 'broken' }, // no location: dropped
      ],
    }));
    const places = await g.nearby({ lat: 14.6, lng: 121, radiusMeters: 3000, maxResults: 20 });
    expect(places).toEqual([{ id: 'p1', name: 'Riverside Park', address: '1 River Rd', lat: 14.6, lng: 121, types: ['park'], mapsUrl: 'https://maps.google.com/?cid=1' }]);

    const call = calls.at(-1)!;
    expect(call.url).toBe('https://places.googleapis.com/v1/places:searchNearby');
    const headers = call.init.headers as Record<string, string>;
    expect(headers['X-Goog-Api-Key']).toBe('server-key');
    expect(headers['X-Goog-FieldMask']).toBe('places.id,places.displayName,places.formattedAddress,places.location,places.types,places.googleMapsUri');
    expect(JSON.parse(call.init.body as string)).toEqual({
      includedTypes: ['park', 'hiking_area'],
      maxResultCount: 20,
      rankPreference: 'DISTANCE',
      locationRestriction: { circle: { center: { latitude: 14.6, longitude: 121 }, radius: 3000 } },
    });
  });

  it('uses Text Search for manual queries', async () => {
    const g = new GooglePlacesProvider('k', ['park'], fakeFetch(200, {}));
    expect(await g.search({ query: 'garden', maxResults: 10 })).toEqual([]);
    expect(calls.at(-1)!.url).toBe('https://places.googleapis.com/v1/places:searchText');
    expect(JSON.parse(calls.at(-1)!.init.body as string)).toEqual({ textQuery: 'garden', pageSize: 10 });
  });

  it('treats 400/401/403 as a server configuration problem (bad key, API not enabled, billing off)', async () => {
    for (const status of [400, 401, 403]) {
      const g = new GooglePlacesProvider('k', ['park'], fakeFetch(status, { error: { message: 'API key not valid' } }));
      await expect(g.nearby({ lat: 0, lng: 0, radiusMeters: 100, maxResults: 1 })).rejects.toBeInstanceOf(PlacesConfigError);
    }
  });

  it('treats quota, 5xx and network failures as upstream errors', async () => {
    for (const status of [429, 500, 503]) {
      const g = new GooglePlacesProvider('k', ['park'], fakeFetch(status, {}));
      await expect(g.search({ query: 'park', maxResults: 1 })).rejects.toBeInstanceOf(PlacesUpstreamError);
    }
    const offline = new GooglePlacesProvider('k', ['park'], (async () => {
      throw new TypeError('fetch failed');
    }) as typeof fetch);
    await expect(offline.search({ query: 'park', maxResults: 1 })).rejects.toBeInstanceOf(PlacesUpstreamError);
  });

  it('recognises the shape of a Google API key without needing a real one', () => {
    expect(looksLikeGoogleApiKey('AIza' + 'x'.repeat(35))).toBe(true);
    expect(looksLikeGoogleApiKey('placeholder-key')).toBe(false);
    expect(looksLikeGoogleApiKey('')).toBe(false);
    expect(looksLikeGoogleApiKey(null)).toBe(false);
  });
});

describe('createPlacesProvider', () => {
  const overpass = { url: 'https://overpass.example/api/interpreter', contact: null, cacheTtlSeconds: 900, maxRequestsPerDay: 500, timeoutSeconds: 25 };
  const base = { includedTypes: ['park'], perUserPerMinute: 30, overpass };
  it('picks Google only for a key shaped like a Google API key', () => {
    const real = createPlacesProvider({ ...base, provider: 'google', googleApiKey: `AIza${'x'.repeat(35)}` });
    expect(real).toBeInstanceOf(GooglePlacesProvider);
    expect(real.enabled).toBe(true);
    for (const key of ['your-key-here', '', null]) {
      const p = createPlacesProvider({ ...base, provider: 'google', googleApiKey: key });
      expect(p.enabled).toBe(false);
      expect(p.unavailableReason).toBe('misconfigured');
    }
    expect(createPlacesProvider({ ...base, provider: 'none', googleApiKey: null }).unavailableReason).toBe('disabled');
  });

  it('picks OpenStreetMap (no key) only when a maintainer contact is configured', () => {
    const osm = createPlacesProvider({ ...base, provider: 'osm', googleApiKey: null, overpass: { ...overpass, contact: 'dev@touchgrass.test' } });
    expect(osm).toBeInstanceOf(OverpassPlacesProvider);
    expect(osm.enabled).toBe(true);
    expect(osm.requiresArea).toBe(true);
    expect(osm.attribution).toBe('© OpenStreetMap contributors');
    const noContact = createPlacesProvider({ ...base, provider: 'osm', googleApiKey: null });
    expect(noContact.enabled).toBe(false);
    expect(noContact.unavailableReason).toBe('misconfigured');
    expect(noContact.name).toBe('osm');
  });
});
