import { afterAll, beforeAll, describe, expect, it } from 'vitest';
import { AppError } from '../src/http/errors.js';
import {
  OUTDOOR_SELECTORS,
  OverpassPlacesProvider,
  buildOverpassQuery,
  overpassRegexLiteral,
  parseOverpassResponse,
  sanitizeNameQuery,
} from '../src/places/overpass.js';
import { PlacesBusyError, PlacesTimeoutError, PlacesUpstreamError } from '../src/places/provider.js';
import { createTestApp, type TestApp } from './helpers/app.js';
import { registerUser, type Session } from './helpers/users.js';

// All Overpass traffic in these tests is mocked: no request reaches a public instance.

const ORIGIN = { lat: 14.6, lng: 121.0 };

const SAMPLE = {
  version: 0.6,
  elements: [
    // A node (has its own coordinates), farther away
    { type: 'node', id: 11, lat: 14.62, lon: 121.0, tags: { name: 'Summit Trailhead', highway: 'trailhead' } },
    // A way (park polygon) with the center that `out center` adds, closest
    {
      type: 'way',
      id: 22,
      center: { lat: 14.601, lon: 121.001 },
      tags: { name: 'Rizal Park', leisure: 'park', 'addr:street': 'Roxas Blvd', 'addr:city': 'Manila' },
    },
    // A relation (nature reserve) with a center
    { type: 'relation', id: 33, center: { lat: 14.61, lon: 121.0 }, tags: { name: 'La Mesa Reserve', leisure: 'nature_reserve' } },
    // Skipped: no name, no coordinates, unknown type, duplicate
    { type: 'node', id: 44, lat: 14.6, lon: 121, tags: { leisure: 'park' } },
    { type: 'way', id: 55, tags: { name: 'No Center Park', leisure: 'park' } },
    { type: 'area', id: 66, lat: 1, lon: 1, tags: { name: 'Area' } },
    { type: 'node', id: 11, lat: 14.62, lon: 121.0, tags: { name: 'Summit Trailhead', highway: 'trailhead' } },
  ],
};

function jsonResponse(body: unknown, status = 200, headers: Record<string, string> = {}): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'content-type': 'application/json', ...headers } });
}

interface Call {
  url: string;
  init: RequestInit;
  query: string;
}

function fakeFetch(handler: (call: Call, n: number) => Response | Promise<Response>) {
  const calls: Call[] = [];
  const impl = (async (url: string, init: RequestInit) => {
    const body = String(init.body ?? '');
    const call = { url, init, query: decodeURIComponent(body.replace(/^data=/, '')) };
    calls.push(call);
    return handler(call, calls.length);
  }) as unknown as typeof fetch;
  return { impl, calls };
}

function provider(fetchImpl: typeof fetch, extra: Partial<ConstructorParameters<typeof OverpassPlacesProvider>[0]> = {}) {
  let now = Date.parse('2026-03-02T02:00:00Z');
  const p = new OverpassPlacesProvider({
    url: 'https://overpass.example/api/interpreter',
    contact: 'owner@touchgrass.test',
    cacheTtlSeconds: 900,
    maxRequestsPerDay: 500,
    timeoutSeconds: 25,
    fetchImpl,
    now: () => now,
    ...extra,
  });
  return { p, advance: (ms: number) => (now += ms) };
}

describe('Overpass query construction', () => {
  it('builds a bounded "around" query for named, public outdoor places with centers for ways/relations', () => {
    const q = buildOverpassQuery({ kind: 'around', lat: 14.6, lng: 121, radiusMeters: 3000 }, null, 20);
    expect(q.startsWith('[out:json][timeout:20][maxsize:67108864];')).toBe(true);
    for (const sel of OUTDOOR_SELECTORS) {
      expect(q).toContain(`nwr${sel}["name"]["access"!~"^(private|no)$"](around:3000,14.6,121);`);
    }
    expect(q.trim().endsWith('out tags center qt 60;')).toBe(true);
  });

  it('builds a bounding-box query (south,west,north,east)', () => {
    const q = buildOverpassQuery({ kind: 'bbox', south: 14.55, west: 120.95, north: 14.6, east: 121 }, null, 20);
    expect(q).toContain('(14.55,120.95,14.6,121);');
    expect(q).not.toContain('around');
  });

  it('turns user text into an escaped, case-insensitive name filter', () => {
    expect(sanitizeNameQuery("  St. Mary's   Park ")).toBe("St. Mary's Park");
    expect(overpassRegexLiteral("St. Mary's Park")).toBe("St\\\\. Mary's Park");
    const q = buildOverpassQuery({ kind: 'bbox', south: 1, west: 1, north: 2, east: 2 }, "St. Mary's Park", 20);
    expect(q).toContain('["name"~"St\\\\. Mary\'s Park",i]');
  });

  it('cannot be used to inject Overpass syntax', () => {
    const hostile = 'park"](around:1e9,0,0);out body;("';
    const cleaned = sanitizeNameQuery(hostile)!;
    expect(cleaned).toBe('park around 1e9,0,0 out body');
    const q = buildOverpassQuery({ kind: 'bbox', south: 1, west: 1, north: 2, east: 2 }, cleaned, 20);
    // Exactly one statement per selector and one output statement: nothing was smuggled in.
    expect(q.match(/;/g)?.length).toBe(1 + OUTDOOR_SELECTORS.length + 2);
    // The words survive only as text inside the quoted name literal, never as a statement.
    expect(q).not.toMatch(/^\s*out body/m);
    expect(q).toContain('["name"~"park around 1e9,0,0 out body",i]');
    expect(sanitizeNameQuery('\\\\[]{}()*+?^$|"')).toBeNull();
    expect(sanitizeNameQuery('Café Ñandú 2')).toBe('Café Ñandú 2');
  });
});

describe('Overpass response parsing', () => {
  it('maps nodes, ways and relations (using centers), skips unusable elements, dedupes and sorts by distance', () => {
    const places = parseOverpassResponse(SAMPLE, ORIGIN);
    expect(places.map((p) => p.id)).toEqual(['osm:way/22', 'osm:relation/33', 'osm:node/11']);
    expect(places[0]).toEqual({
      id: 'osm:way/22',
      name: 'Rizal Park',
      address: 'Roxas Blvd, Manila',
      lat: 14.601,
      lng: 121.001,
      types: ['park'],
      mapsUrl: 'https://www.openstreetmap.org/way/22',
    });
    expect(places[1]!.types).toEqual(['nature_reserve']);
    expect(places[2]!.types).toEqual(['trailhead']);
    expect(places[2]!.address).toBeNull();
  });

  it('rejects malformed payloads', () => {
    expect(() => parseOverpassResponse({ nope: true }, ORIGIN)).toThrow(PlacesUpstreamError);
    expect(() => parseOverpassResponse(null, ORIGIN)).toThrow(PlacesUpstreamError);
    expect(parseOverpassResponse({ elements: [] }, ORIGIN)).toEqual([]);
  });
});

describe('OverpassPlacesProvider', () => {
  it('identifies the app with a User-Agent and contact, and posts a form-encoded query', async () => {
    const f = fakeFetch(() => jsonResponse(SAMPLE));
    const { p } = provider(f.impl);
    const places = await p.nearby({ lat: 14.60012, lng: 120.99987, radiusMeters: 50000, maxResults: 2 });
    expect(places).toHaveLength(2);
    const headers = f.calls[0]!.init.headers as Record<string, string>;
    expect(headers['User-Agent']).toBe('TouchGrass/2.0 (outdoor quest app; contact: owner@touchgrass.test)');
    expect(headers['Content-Type']).toBe('application/x-www-form-urlencoded');
    expect(f.calls[0]!.init.method).toBe('POST');
    // Radius capped at 10 km and the point rounded to 3 decimals (~110 m).
    expect(f.calls[0]!.query).toContain('(around:10000,14.6,121);');
  });

  it('answers repeated searches for the same area from the cache until the TTL passes', async () => {
    const f = fakeFetch(() => jsonResponse(SAMPLE));
    const { p, advance } = provider(f.impl);
    const area = { south: 14.55, west: 120.95, north: 14.65, east: 121.05, maxResults: 30 };
    await p.area(area);
    await p.area({ ...area, south: 14.55004 }); // rounds to the same 4-decimal box
    expect(f.calls).toHaveLength(1);
    await p.area({ ...area, query: 'rizal' });
    expect(f.calls).toHaveLength(2); // different name filter = different key
    advance(901_000);
    await p.area(area);
    expect(f.calls).toHaveLength(3);
  });

  it('requires an area or point for name search and refuses oversized boxes', async () => {
    const f = fakeFetch(() => jsonResponse(SAMPLE));
    const { p } = provider(f.impl);
    expect(() => p.search({ query: 'park', maxResults: 20 })).toThrow(AppError);
    try {
      p.search({ query: 'park', maxResults: 20 });
    } catch (e) {
      expect((e as AppError).code).toBe('PLACES_AREA_REQUIRED');
    }
    try {
      p.area({ south: 14, west: 120, north: 15, east: 121, maxResults: 30 });
      expect.unreachable();
    } catch (e) {
      expect((e as AppError).code).toBe('PLACES_AREA_TOO_LARGE');
    }
    expect(f.calls).toHaveLength(0);
    await p.search({ query: 'garden', lat: 14.6, lng: 121, maxResults: 20 });
    expect(f.calls[0]!.query).toContain('["name"~"garden",i]');
  });

  it('maps client timeouts and server "timed out" remarks to PlacesTimeoutError', async () => {
    const timedOut = fakeFetch(() => {
      throw Object.assign(new Error('The operation was aborted due to timeout'), { name: 'TimeoutError' });
    });
    await expect(provider(timedOut.impl).p.nearby({ lat: 1, lng: 1, radiusMeters: 1000, maxResults: 5 })).rejects.toBeInstanceOf(PlacesTimeoutError);
    const remark = fakeFetch(() => jsonResponse({ elements: [], remark: 'runtime error: Query timed out in "query" at line 3 after 21 seconds.' }));
    await expect(provider(remark.impl).p.nearby({ lat: 1, lng: 1, radiusMeters: 1000, maxResults: 5 })).rejects.toBeInstanceOf(PlacesTimeoutError);
  });

  it('backs off after overload (429/504), honouring Retry-After, without hammering the server', async () => {
    let status = 429;
    const f = fakeFetch(() => (status === 200 ? jsonResponse(SAMPLE) : new Response('busy', { status, headers: { 'retry-after': '120' } })));
    const { p, advance } = provider(f.impl);
    const q = { lat: 1, lng: 1, radiusMeters: 1000, maxResults: 5 };
    const first = await p.nearby(q).catch((e) => e);
    expect(first).toBeInstanceOf(PlacesBusyError);
    expect(first.retryAfterSeconds).toBe(120);
    // During the cooldown nothing is sent.
    await expect(p.nearby({ ...q, lat: 2 })).rejects.toBeInstanceOf(PlacesBusyError);
    expect(f.calls).toHaveLength(1);
    advance(121_000);
    status = 504;
    const second = await p.nearby({ ...q, lat: 3 }).catch((e) => e);
    expect(second).toBeInstanceOf(PlacesBusyError);
    expect(second.retryAfterSeconds).toBe(120); // Retry-After (120 s) beats the 60 s second backoff step
    advance(121_000);
    status = 200;
    await expect(p.nearby({ ...q, lat: 4 })).resolves.toHaveLength(3);
    expect(f.calls).toHaveLength(3);
  });

  it('rejects malformed and oversized responses', async () => {
    const bad = fakeFetch(() => new Response('<html>oops</html>', { status: 200 }));
    await expect(provider(bad.impl).p.nearby({ lat: 1, lng: 1, radiusMeters: 1000, maxResults: 5 })).rejects.toBeInstanceOf(PlacesUpstreamError);
    const huge = fakeFetch(() => new Response('x'.repeat(10), { status: 200, headers: { 'content-length': String(5 * 1024 * 1024) } }));
    await expect(provider(huge.impl).p.nearby({ lat: 1, lng: 1, radiusMeters: 1000, maxResults: 5 })).rejects.toThrow(/too large/);
    const streamed = fakeFetch(() => new Response(JSON.stringify({ elements: [], pad: 'x'.repeat(3 * 1024 * 1024) }), { status: 200 }));
    await expect(provider(streamed.impl).p.nearby({ lat: 1, lng: 1, radiusMeters: 1000, maxResults: 5 })).rejects.toThrow(/too large/);
    const err500 = fakeFetch(() => new Response('', { status: 500 }));
    await expect(provider(err500.impl).p.nearby({ lat: 1, lng: 1, radiusMeters: 1000, maxResults: 5 })).rejects.toBeInstanceOf(PlacesUpstreamError);
  });

  it('enforces the daily request budget (cache hits are free)', async () => {
    const f = fakeFetch(() => jsonResponse(SAMPLE));
    const { p, advance } = provider(f.impl, { maxRequestsPerDay: 2 });
    await p.nearby({ lat: 1, lng: 1, radiusMeters: 1000, maxResults: 5 });
    await p.nearby({ lat: 1, lng: 1, radiusMeters: 1000, maxResults: 5 }); // cached
    await p.nearby({ lat: 2, lng: 2, radiusMeters: 1000, maxResults: 5 });
    const over = await p.nearby({ lat: 3, lng: 3, radiusMeters: 1000, maxResults: 5 }).catch((e) => e);
    expect(over).toBeInstanceOf(PlacesBusyError);
    expect(f.calls).toHaveLength(2);
    advance(24 * 3600 * 1000); // next UTC day
    await expect(p.nearby({ lat: 3, lng: 3, radiusMeters: 1000, maxResults: 5 })).resolves.toBeDefined();
  });

  it('sends at most one request at a time (others queue, never fan out)', async () => {
    let release!: () => void;
    let inFlight = 0;
    let maxInFlight = 0;
    const f = fakeFetch(async (_call, n) => {
      inFlight++;
      maxInFlight = Math.max(maxInFlight, inFlight);
      if (n === 1) await new Promise<void>((r) => (release = r));
      inFlight--;
      return jsonResponse(SAMPLE);
    });
    const { p } = provider(f.impl);
    const a = p.nearby({ lat: 1, lng: 1, radiusMeters: 1000, maxResults: 5 });
    const b = p.nearby({ lat: 2, lng: 2, radiusMeters: 1000, maxResults: 5 });
    await new Promise((r) => setTimeout(r, 10));
    expect(f.calls).toHaveLength(1);
    release();
    await Promise.all([a, b]);
    expect(f.calls).toHaveLength(2);
    expect(maxInFlight).toBe(1);
  });
});

describe('places routes with the OSM provider', () => {
  let t: TestApp;
  let s: Session;
  let mode: 'ok' | 'busy' | 'timeout' | 'malformed' = 'ok';
  const f = fakeFetch(() => {
    if (mode === 'busy') return new Response('', { status: 429, headers: { 'retry-after': '90' } });
    if (mode === 'timeout') throw Object.assign(new Error('timeout'), { name: 'TimeoutError' });
    if (mode === 'malformed') return new Response('not json', { status: 200 });
    return jsonResponse(SAMPLE);
  });

  beforeAll(async () => {
    const p = new OverpassPlacesProvider({
      url: 'https://overpass.example/api/interpreter',
      contact: 'owner@touchgrass.test',
      cacheTtlSeconds: 0, // no caching here, so every request reaches the fake
      maxRequestsPerDay: 1000,
      timeoutSeconds: 25,
      fetchImpl: f.impl,
    });
    t = await createTestApp({ seed: false, placesProvider: p });
    s = await registerUser(t.app);
  });
  afterAll(async () => t.close());

  it('reports OSM capabilities on /places/status', async () => {
    const res = await t.app.inject({ method: 'GET', url: '/api/v1/places/status', headers: s.auth });
    expect(res.json()).toEqual({
      enabled: true,
      provider: 'osm',
      attribution: '© OpenStreetMap contributors',
      attributionUrl: 'https://www.openstreetmap.org/copyright',
      requiresArea: true,
      reason: null,
    });
  });

  it('searches the visible area and returns attributed results', async () => {
    const res = await t.app.inject({ method: 'GET', url: '/api/v1/places/area?south=14.55&west=120.95&north=14.65&east=121.05', headers: s.auth });
    expect(res.statusCode).toBe(200);
    expect(res.json()).toMatchObject({ provider: 'osm', attributionUrl: 'https://www.openstreetmap.org/copyright' });
    expect(res.json().items).toHaveLength(3);
  });

  it('explains when a name search needs an area, and when the area is too large', async () => {
    const noArea = await t.app.inject({ method: 'GET', url: '/api/v1/places/search?q=park', headers: s.auth });
    expect(noArea.statusCode).toBe(400);
    expect(noArea.json().error.code).toBe('PLACES_AREA_REQUIRED');
    const big = await t.app.inject({ method: 'GET', url: '/api/v1/places/area?south=14&west=120&north=15&east=121', headers: s.auth });
    expect(big.json().error.code).toBe('PLACES_AREA_TOO_LARGE');
  });

  it('maps overload, timeout and malformed answers to distinct errors', async () => {
    mode = 'busy';
    const busy = await t.app.inject({ method: 'GET', url: '/api/v1/places/nearby?lat=14.6&lng=121', headers: s.auth });
    expect(busy.statusCode).toBe(503);
    expect(busy.json().error.code).toBe('PLACES_BUSY');
    expect(Number(busy.headers['retry-after'])).toBeGreaterThanOrEqual(90);
  });

  it('maps a timeout to 504 PLACES_TIMEOUT and nonsense to 502', async () => {
    const fresh = new OverpassPlacesProvider({
      url: 'https://overpass.example/api/interpreter',
      contact: 'owner@touchgrass.test',
      cacheTtlSeconds: 0,
      maxRequestsPerDay: 1000,
      timeoutSeconds: 25,
      fetchImpl: f.impl,
    });
    const t2 = await createTestApp({ seed: false, placesProvider: fresh });
    try {
      const s2 = await registerUser(t2.app);
      mode = 'timeout';
      const timeout = await t2.app.inject({ method: 'GET', url: '/api/v1/places/nearby?lat=14.6&lng=121', headers: s2.auth });
      expect(timeout.statusCode).toBe(504);
      expect(timeout.json().error.code).toBe('PLACES_TIMEOUT');
      mode = 'malformed';
      const bad = await t2.app.inject({ method: 'GET', url: '/api/v1/places/nearby?lat=14.7&lng=121', headers: s2.auth });
      expect(bad.statusCode).toBe(502);
      expect(bad.json().error.code).toBe('PLACES_UPSTREAM_ERROR');
    } finally {
      mode = 'ok';
      await t2.close();
    }
  });
});
