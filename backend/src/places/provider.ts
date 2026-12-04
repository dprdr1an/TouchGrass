/**
 * Provider-neutral place search. Screens and routes depend only on this interface, so a
 * different provider (Mapbox, Foursquare, a self-hosted OSM geocoder) can be swapped in by
 * adding one implementation.
 *
 * Results are passed straight through to the caller. They are never stored or cached
 * (Google's Places terms only exempt place IDs from caching restrictions).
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

export interface PlacesProvider {
  /** "google", "none", ... */
  readonly name: string;
  /** False when place search can't run on this server (switched off, or no usable key). */
  readonly enabled: boolean;
  /** Why it is unavailable: null when enabled. */
  readonly unavailableReason: PlacesUnavailableReason | null;
  /** Text the client must show next to results (provider attribution requirements). */
  readonly attribution: string;
  nearby(query: NearbyQuery): Promise<Place[]>;
  search(query: TextQuery): Promise<Place[]>;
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

/** Thrown by providers when the upstream service fails or times out; mapped to 502 by the routes. */
export class PlacesUpstreamError extends Error {
  constructor(public readonly upstreamStatus: number) {
    super(`Places provider responded with HTTP ${upstreamStatus}`);
    this.name = 'PlacesUpstreamError';
  }
}
