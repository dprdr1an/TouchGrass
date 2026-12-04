/**
 * Provider-neutral place search. Screens and routes depend only on this interface, so a
 * different provider can be swapped in by adding one implementation.
 *
 * Storage rules differ per provider: Google results are passed straight through and never
 * cached (Google's Places terms only exempt place IDs); OpenStreetMap results may be cached
 * briefly in memory (ODbL data, attributed to OpenStreetMap contributors). Nothing is written
 * to the database.
 */
export interface Place {
  /** Provider's place ID (Google place IDs may be stored; nothing else is). */
  id: string;
  name: string;
  address: string | null;
  lat: number;
  lng: number;
  types: string[];
  /** Deep link that opens the place in the provider's own app or site. */
  mapsUrl: string | null;
}

export interface NearbyQuery {
  lat: number;
  lng: number;
  radiusMeters: number;
  maxResults: number;
}

export interface TextQuery {
  query: string;
  lat?: number;
  lng?: number;
  radiusMeters?: number;
  maxResults: number;
}

/** A map viewport ("Search this area"). Degrees; south < north, west < east (no antimeridian wrap). */
export interface AreaQuery {
  south: number;
  west: number;
  north: number;
  east: number;
  /** Optional name filter within the area. */
  query?: string;
  maxResults: number;
}

export interface PlacesProvider {
  /** "google", "none", ... */
  readonly name: string;
  /** False when place search can't run on this server (switched off, or no usable key). */
  readonly enabled: boolean;
  /** Why it is unavailable: null when enabled. */
  readonly unavailableReason: PlacesUnavailableReason | null;
  /** Text the client must show next to results (provider attribution requirements). */
  readonly attribution: string;
  /** Link for the attribution (licence/terms page), or null. */
  readonly attributionUrl: string | null;
  /**
   * True when text search needs a point or area (OSM has no global geocoder here). The app then
   * searches the visible map area instead of the whole world.
   */
  readonly requiresArea: boolean;
  nearby(query: NearbyQuery): Promise<Place[]>;
  search(query: TextQuery): Promise<Place[]>;
  area(query: AreaQuery): Promise<Place[]>;
}

/** `disabled`: PLACES_PROVIDER=none. `misconfigured`: a provider is selected but its key is missing or a placeholder. */
export type PlacesUnavailableReason = 'disabled' | 'misconfigured';

/**
 * Thrown when the provider rejects our credentials or project setup (invalid key, API not
 * enabled, billing off, key restrictions). Mapped to 503 PLACES_MISCONFIGURED: retrying won't
 * help, the server owner has to fix the configuration.
 */
export class PlacesConfigError extends Error {
  constructor(public readonly upstreamStatus: number) {
    super(`Places provider rejected the server's credentials or setup (HTTP ${upstreamStatus})`);
    this.name = 'PlacesConfigError';
  }
}

/** Thrown by providers when the upstream service fails or answers nonsense; mapped to 502 by the routes. */
export class PlacesUpstreamError extends Error {
  constructor(
    public readonly upstreamStatus: number,
    reason = `HTTP ${upstreamStatus}`,
  ) {
    super(`Places provider error: ${reason}`);
    this.name = 'PlacesUpstreamError';
  }
}

/** The provider is overloaded, rate-limiting us, or our own daily budget is used up; mapped to 503 PLACES_BUSY. */
export class PlacesBusyError extends Error {
  constructor(public readonly retryAfterSeconds: number) {
    super(`Places provider busy; retry after ${retryAfterSeconds}s`);
    this.name = 'PlacesBusyError';
  }
}

/** The provider didn't answer in time; mapped to 504 PLACES_TIMEOUT. */
export class PlacesTimeoutError extends Error {
  constructor() {
    super('Places provider timed out');
    this.name = 'PlacesTimeoutError';
  }
}
