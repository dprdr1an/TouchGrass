import { Errors } from '../http/errors.js';
import { Gate, TtlCache } from './cache.js';
import { haversineMeters } from './google.js';
import {
  PlacesBusyError,
  PlacesTimeoutError,
  PlacesUpstreamError,
  type AreaQuery,
  type NearbyQuery,
  type Place,
  type PlacesProvider,
  type TextQuery,
} from './provider.js';

/**
 * OpenStreetMap place search through an Overpass API instance (PLACES_PROVIDER=osm).
 *
 * Public Overpass instances are shared, volunteer-run services, so this provider is deliberately
 * gentle:
 * - one request in flight at a time (a few more may queue), never fanned out to other instances;
 * - a server-wide daily budget (OVERPASS_MAX_REQUESTS_PER_DAY) and the per-user route rate limit;
 * - a short in-memory cache keyed by the rounded search area;
 * - backoff after 429/503/504 or an overload remark, with Retry-After passed to the client;
 * - a client timeout, a server-side [timeout] and [maxsize], and a response size cap;
 * - a User-Agent naming the app and a maintainer contact (OSM_CONTACT).
 *
 * Results are OpenStreetMap data (© OpenStreetMap contributors, ODbL): the attribution is sent
 * with every response and shown by the app.
 */

/** Largest nearby/search radius sent to Overpass (metres). */
export const MAX_RADIUS_METERS = 10000;
/** Largest "search this area" box, in degrees on each side (~28 km at the equator). */
export const MAX_AREA_SPAN_DEGREES = 0.25;
/** Overpass may return a few more than we show; dedupe/sort, then cut. */
const OUTPUT_LIMIT = 60;
const MAX_RESPONSE_BYTES = 2 * 1024 * 1024;
/** Memory ceiling we ask the Overpass server to use for one query. */
const SERVER_MAXSIZE_BYTES = 64 * 1024 * 1024;
const BACKOFF_START_MS = 30_000;
const BACKOFF_MAX_MS = 10 * 60_000;
const CACHE_MAX_ENTRIES = 200;

/** Outdoor features we look for. Every selector also requires a name and public access. */
export const OUTDOOR_SELECTORS = [
  '["leisure"~"^(park|garden|nature_reserve)$"]',
  '["boundary"="national_park"]',
  '["highway"="trailhead"]',
  '["route"="hiking"]',
  '["natural"="beach"]',
  '["tourism"~"^(camp_site|picnic_site)$"]',
] as const;

export type OverpassScope =
  | { kind: 'around'; lat: number; lng: number; radiusMeters: number }
  | { kind: 'bbox'; south: number; west: number; north: number; east: number };

type Fetch = typeof fetch;

export interface OverpassOptions {
  url: string;
  contact: string;
  cacheTtlSeconds: number;
  maxRequestsPerDay: number;
  timeoutSeconds: number;
  appVersion?: string;
  fetchImpl?: Fetch;
  now?: () => number;
}

interface OverpassElement {
  type?: unknown;
  id?: unknown;
  lat?: unknown;
  lon?: unknown;
  center?: { lat?: unknown; lon?: unknown };
  tags?: Record<string, unknown>;
}

export class OverpassPlacesProvider implements PlacesProvider {
  readonly name = 'osm';
  readonly enabled = true;
  readonly unavailableReason = null;
  readonly attribution = '© OpenStreetMap contributors';
  readonly attributionUrl = 'https://www.openstreetmap.org/copyright';
  readonly requiresArea = true;

  private readonly fetchImpl: Fetch;
  private readonly now: () => number;
  private readonly cache: TtlCache<Place[]>;
  private readonly gate = new Gate(1, 4);
  private readonly userAgent: string;
  private backoffMs = 0;
  private cooldownUntil = 0;
  private budgetDay = '';
  private usedToday = 0;

  constructor(private readonly options: OverpassOptions) {
    this.fetchImpl = options.fetchImpl ?? fetch;
    this.now = options.now ?? Date.now;
    this.cache = new TtlCache<Place[]>(options.cacheTtlSeconds * 1000, CACHE_MAX_ENTRIES, this.now);
    this.userAgent = `TouchGrass/${options.appVersion ?? '2.0'} (outdoor quest app; contact: ${options.contact})`;
  }

  nearby(q: NearbyQuery): Promise<Place[]> {
    const lat = round(q.lat, 3);
    const lng = round(q.lng, 3);
    const radiusMeters = Math.min(MAX_RADIUS_METERS, Math.max(100, Math.round(q.radiusMeters)));
    return this.run({ kind: 'around', lat, lng, radiusMeters }, null, { lat, lng }, q.maxResults);
  }

  search(q: TextQuery): Promise<Place[]> {
    // Overpass is not a geocoder: a name search needs a place to look around.
    if (q.lat === undefined || q.lng === undefined) throw Errors.placesAreaRequired();
    const name = requireName(q.query);
    const lat = round(q.lat, 3);
    const lng = round(q.lng, 3);
    const radiusMeters = Math.min(MAX_RADIUS_METERS, q.radiusMeters ?? MAX_RADIUS_METERS);
    return this.run({ kind: 'around', lat, lng, radiusMeters }, name, { lat, lng }, q.maxResults);
  }

  area(q: AreaQuery): Promise<Place[]> {
    const box = {
      kind: 'bbox' as const,
      south: round(q.south, 4),
      west: round(q.west, 4),
      north: round(q.north, 4),
      east: round(q.east, 4),
    };
    if (box.north - box.south > MAX_AREA_SPAN_DEGREES || box.east - box.west > MAX_AREA_SPAN_DEGREES) {
      throw Errors.placesAreaTooLarge();
    }
    const name = q.query ? requireName(q.query) : null;
    const center = { lat: (box.south + box.north) / 2, lng: (box.west + box.east) / 2 };
    return this.run(box, name, center, q.maxResults);
  }

  private async run(scope: OverpassScope, name: string | null, origin: { lat: number; lng: number }, max: number): Promise<Place[]> {
    const key = cacheKey(scope, name);
    const cached = this.cache.get(key);
    if (cached) return cached.slice(0, max);
    const json = await this.fetchOverpass(buildOverpassQuery(scope, name, this.serverTimeoutSeconds()));
    const places = parseOverpassResponse(json, origin);
    this.cache.set(key, places);
    return places.slice(0, max);
  }

  private serverTimeoutSeconds(): number {
    return Math.max(5, this.options.timeoutSeconds - 5);
  }

  private async fetchOverpass(query: string): Promise<unknown> {
    const now = this.now();
    if (now < this.cooldownUntil) throw new PlacesBusyError(Math.ceil((this.cooldownUntil - now) / 1000));
    this.rollBudget(now);
    if (this.usedToday >= this.options.maxRequestsPerDay) throw new PlacesBusyError(secondsUntilUtcMidnight(now));

    if (!(await this.gate.acquire())) throw new PlacesBusyError(30);
    try {
      this.usedToday++;
      let res: Response;
      try {
        res = await this.fetchImpl(this.options.url, {
          method: 'POST',
          headers: {
            'Content-Type': 'application/x-www-form-urlencoded',
            Accept: 'application/json',
            'User-Agent': this.userAgent,
          },
          body: `data=${encodeURIComponent(query)}`,
          signal: AbortSignal.timeout(this.options.timeoutSeconds * 1000),
        });
      } catch (err) {
        const name = (err as Error)?.name;
        if (name === 'TimeoutError' || name === 'AbortError') throw new PlacesTimeoutError();
        throw new PlacesUpstreamError(0, 'network error');
      }
      if (res.status === 429 || res.status === 503 || res.status === 504) {
        throw new PlacesBusyError(this.startBackoff(retryAfterSeconds(res.headers.get('retry-after'))));
      }
      if (!res.ok) throw new PlacesUpstreamError(res.status);
      const text = await readLimited(res, MAX_RESPONSE_BYTES);
      let json: unknown;
      try {
        json = JSON.parse(text);
      } catch {
        throw new PlacesUpstreamError(res.status, 'malformed JSON');
      }
      const remark = typeof (json as { remark?: unknown })?.remark === 'string' ? (json as { remark: string }).remark : '';
      if (/timed out/i.test(remark)) throw new PlacesTimeoutError();
      if (/out of memory|rate_limited|too busy/i.test(remark)) throw new PlacesBusyError(this.startBackoff(0));
      this.backoffMs = 0;
      return json;
    } finally {
      this.gate.release();
    }
  }

  /** Doubles the pause after each overload signal (30 s … 10 min), honouring Retry-After. */
  private startBackoff(retryAfter: number): number {
    this.backoffMs = Math.min(BACKOFF_MAX_MS, this.backoffMs === 0 ? BACKOFF_START_MS : this.backoffMs * 2);
    const waitMs = Math.max(this.backoffMs, retryAfter * 1000);
    this.cooldownUntil = this.now() + waitMs;
    return Math.ceil(waitMs / 1000);
  }

  private rollBudget(now: number): void {
    const day = new Date(now).toISOString().slice(0, 10);
    if (day !== this.budgetDay) {
      this.budgetDay = day;
      this.usedToday = 0;
    }
  }
}

// ----- query construction (exported for tests) -----

/**
 * Builds a bounded Overpass QL query for named, publicly accessible outdoor places. The name
 * filter, if any, must already be sanitized with {@link sanitizeNameQuery}.
 */
export function buildOverpassQuery(scope: OverpassScope, name: string | null, timeoutSeconds: number): string {
  const where =
    scope.kind === 'around'
      ? `(around:${Math.round(scope.radiusMeters)},${num(scope.lat)},${num(scope.lng)})`
      : `(${num(scope.south)},${num(scope.west)},${num(scope.north)},${num(scope.east)})`;
  const nameFilter = name ? `["name"~"${overpassRegexLiteral(name)}",i]` : '["name"]';
  const access = '["access"!~"^(private|no)$"]';
  const lines = OUTDOOR_SELECTORS.map((sel) => `  nwr${sel}${nameFilter}${access}${where};`);
  return [
    `[out:json][timeout:${Math.round(timeoutSeconds)}][maxsize:${SERVER_MAXSIZE_BYTES}];`,
    '(',
    ...lines,
    ');',
    `out tags center qt ${OUTPUT_LIMIT};`,
  ].join('\n');
}

/**
 * Keeps letters, digits, spaces and a little punctuation (' ’ . - & ,), collapses spaces and caps
 * the length. Everything else (quotes, brackets, backslashes, regex operators, semicolons) is
 * removed, so user text can never become Overpass syntax. Returns null if nothing usable is left.
 */
export function sanitizeNameQuery(input: string): string | null {
  const cleaned = input
    .normalize('NFC')
    .replace(/[^\p{L}\p{N}\s'’.\-&,]/gu, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 60)
    .trim();
  return cleaned.length >= 2 ? cleaned : null;
}

/** Turns sanitized text into the body of a quoted Overpass regex: escape regex, then QL string. */
export function overpassRegexLiteral(sanitized: string): string {
  const regex = sanitized.replace(/[.\\^$|?*+()[\]{}]/g, '\\$&');
  return regex.replace(/\\/g, '\\\\').replace(/"/g, '\\"');
}

function requireName(input: string): string {
  const name = sanitizeNameQuery(input);
  if (!name) throw Errors.validation('Search text needs at least two letters or numbers.', [{ field: 'q', message: 'needs letters or numbers' }]);
  return name;
}

function num(value: number): string {
  return Number(value.toFixed(6)).toString();
}

function round(value: number, places: number): number {
  const f = 10 ** places;
  return Math.round(value * f) / f;
}

function cacheKey(scope: OverpassScope, name: string | null): string {
  const where =
    scope.kind === 'around'
      ? `a:${scope.lat}:${scope.lng}:${scope.radiusMeters}`
      : `b:${scope.south}:${scope.west}:${scope.north}:${scope.east}`;
  return `${where}|${name ? name.toLowerCase() : ''}`;
}

// ----- response parsing (exported for tests) -----

const KIND_LABELS: Array<[string, string, (v: string) => boolean]> = [
  ['leisure', 'park', (v) => v === 'park'],
  ['leisure', 'garden', (v) => v === 'garden'],
  ['leisure', 'nature_reserve', (v) => v === 'nature_reserve'],
  ['boundary', 'national_park', (v) => v === 'national_park'],
  ['highway', 'trailhead', (v) => v === 'trailhead'],
  ['route', 'hiking_route', (v) => v === 'hiking'],
  ['natural', 'beach', (v) => v === 'beach'],
  ['tourism', 'campground', (v) => v === 'camp_site'],
  ['tourism', 'picnic_site', (v) => v === 'picnic_site'],
];

/**
 * Converts an Overpass JSON response into places: nodes use their own coordinates, ways and
 * relations the `center` that `out center` adds. Unnamed or coordinate-less elements are skipped,
 * duplicates removed, and the rest sorted by distance from `origin`.
 */
export function parseOverpassResponse(json: unknown, origin: { lat: number; lng: number }): Place[] {
  const elements = (json as { elements?: unknown })?.elements;
  if (!Array.isArray(elements)) throw new PlacesUpstreamError(200, 'malformed response (no elements)');
  const seen = new Set<string>();
  const places: Array<Place & { distance: number }> = [];
  for (const raw of elements as OverpassElement[]) {
    if (!raw || typeof raw !== 'object') continue;
    const type = raw.type;
    if (type !== 'node' && type !== 'way' && type !== 'relation') continue;
    if (typeof raw.id !== 'number' || !Number.isSafeInteger(raw.id)) continue;
    const point = type === 'node' ? { lat: raw.lat, lon: raw.lon } : { lat: raw.center?.lat, lon: raw.center?.lon };
    if (!isCoord(point.lat, 90) || !isCoord(point.lon, 180)) continue;
    const tags = stringTags(raw.tags);
    const name = tags.name?.trim();
    if (!name) continue;
    const id = `osm:${type}/${raw.id}`;
    if (seen.has(id)) continue;
    seen.add(id);
    const lat = point.lat as number;
    const lng = point.lon as number;
    places.push({
      id,
      name: name.slice(0, 120),
      address: formatAddress(tags),
      lat,
      lng,
      types: kindsOf(tags),
      mapsUrl: `https://www.openstreetmap.org/${type}/${raw.id}`,
      distance: haversineMeters(origin.lat, origin.lng, lat, lng),
    });
  }
  places.sort((a, b) => a.distance - b.distance);
  return places.map(({ distance: _d, ...p }) => p);
}

function isCoord(value: unknown, limit: number): boolean {
  return typeof value === 'number' && Number.isFinite(value) && Math.abs(value) <= limit;
}

function stringTags(tags: unknown): Record<string, string> {
  const out: Record<string, string> = {};
  if (!tags || typeof tags !== 'object') return out;
  for (const [k, v] of Object.entries(tags as Record<string, unknown>)) if (typeof v === 'string') out[k] = v;
  return out;
}

function kindsOf(tags: Record<string, string>): string[] {
  const kinds = KIND_LABELS.filter(([key, , match]) => tags[key] !== undefined && match(tags[key]!)).map(([, label]) => label);
  return kinds.length > 0 ? kinds : ['outdoor'];
}

function formatAddress(tags: Record<string, string>): string | null {
  const street = [tags['addr:housenumber'], tags['addr:street']].filter(Boolean).join(' ');
  const parts = [street, tags['addr:city']].filter((p) => p && p.trim().length > 0);
  return parts.length > 0 ? parts.join(', ').slice(0, 200) : null;
}

// ----- HTTP helpers -----

async function readLimited(res: Response, maxBytes: number): Promise<string> {
  const declared = Number(res.headers.get('content-length') ?? 0);
  if (declared > maxBytes) throw new PlacesUpstreamError(res.status, 'response too large');
  if (!res.body) return '';
  const reader = res.body.getReader();
  const chunks: Uint8Array[] = [];
  let total = 0;
  for (;;) {
    const { done, value } = await reader.read();
    if (done) break;
    total += value.byteLength;
    if (total > maxBytes) {
      await reader.cancel().catch(() => undefined);
      throw new PlacesUpstreamError(res.status, 'response too large');
    }
    chunks.push(value);
  }
  return Buffer.concat(chunks).toString('utf8');
}

function retryAfterSeconds(header: string | null): number {
  if (!header) return 0;
  const seconds = Number(header);
  if (Number.isFinite(seconds) && seconds >= 0) return Math.min(seconds, 3600);
  const date = Date.parse(header);
  return Number.isFinite(date) ? Math.max(0, Math.min(3600, Math.ceil((date - Date.now()) / 1000))) : 0;
}

function secondsUntilUtcMidnight(now: number): number {
  const d = new Date(now);
  const next = Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate() + 1);
  return Math.ceil((next - now) / 1000);
}
