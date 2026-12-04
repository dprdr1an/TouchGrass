import { PlacesConfigError, PlacesUpstreamError, type AreaQuery, type NearbyQuery, type Place, type PlacesProvider, type TextQuery } from './provider.js';

const BASE = 'https://places.googleapis.com/v1';
/**
 * Only the fields the app shows. The field mask decides the billed SKU (these are
 * "Pro"-level fields); add fields deliberately, never "*".
 */
const FIELD_MASK = 'places.id,places.displayName,places.formattedAddress,places.location,places.types,places.googleMapsUri';
const TIMEOUT_MS = 8000;

interface GooglePlace {
  id?: string;
  displayName?: { text?: string };
  formattedAddress?: string;
  location?: { latitude?: number; longitude?: number };
  types?: string[];
  googleMapsUri?: string;
}

type Fetch = typeof fetch;

/**
 * Google Places API (New) called from the server with a server-restricted key, so the key
 * never ships in the Android app.
 */
export class GooglePlacesProvider implements PlacesProvider {
  readonly name = 'google';
  readonly enabled = true;
  readonly unavailableReason = null;
  readonly attribution = 'Google Maps';
  readonly attributionUrl = null;
  readonly requiresArea = false;

  constructor(
    private readonly apiKey: string,
    private readonly includedTypes: string[],
    private readonly fetchImpl: Fetch = fetch,
  ) {}

  nearby(q: NearbyQuery): Promise<Place[]> {
    return this.call('places:searchNearby', {
      includedTypes: this.includedTypes,
      maxResultCount: q.maxResults,
      rankPreference: 'DISTANCE',
      locationRestriction: { circle: { center: { latitude: q.lat, longitude: q.lng }, radius: q.radiusMeters } },
    });
  }

  search(q: TextQuery): Promise<Place[]> {
    const body: Record<string, unknown> = { textQuery: q.query, pageSize: q.maxResults };
    if (q.lat !== undefined && q.lng !== undefined) {
      body.locationBias = { circle: { center: { latitude: q.lat, longitude: q.lng }, radius: q.radiusMeters ?? 10000 } };
    }
    return this.call('places:searchText', body);
  }

  /**
   * Visible-map search. With a name: Text Search restricted to the rectangle. Without: Nearby
   * Search over the circle that covers the rectangle (Nearby Search only takes circles).
   * Google results must only be drawn on a Google map; the app enforces that.
   */
  area(q: AreaQuery): Promise<Place[]> {
    if (q.query) {
      return this.call('places:searchText', {
        textQuery: q.query,
        pageSize: q.maxResults,
        locationRestriction: {
          rectangle: { low: { latitude: q.south, longitude: q.west }, high: { latitude: q.north, longitude: q.east } },
        },
      });
    }
    const lat = (q.south + q.north) / 2;
    const lng = (q.west + q.east) / 2;
    const radius = Math.min(50000, Math.max(100, haversineMeters(lat, lng, q.north, q.east)));
    return this.nearby({ lat, lng, radiusMeters: Math.round(radius), maxResults: q.maxResults });
  }

  private async call(path: string, body: unknown): Promise<Place[]> {
    let res: Response;
    try {
      res = await this.fetchImpl(`${BASE}/${path}`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'X-Goog-Api-Key': this.apiKey,
          'X-Goog-FieldMask': FIELD_MASK,
        },
        body: JSON.stringify(body),
        signal: AbortSignal.timeout(TIMEOUT_MS),
      });
    } catch {
      throw new PlacesUpstreamError(0);
    }
    // Don't read or log the error body: it can echo request details.
    // Our own parameters are validated before we call Google, so 400/401/403 here mean the key
    // or project is wrong (invalid key, Places API (New) not enabled, billing off, restricted).
    if (res.status === 400 || res.status === 401 || res.status === 403) throw new PlacesConfigError(res.status);
    if (!res.ok) throw new PlacesUpstreamError(res.status);
    const json = (await res.json()) as { places?: GooglePlace[] };
    return (json.places ?? [])
      .filter((p) => p.id && p.location?.latitude !== undefined && p.location?.longitude !== undefined)
      .map((p) => ({
        id: p.id!,
        name: p.displayName?.text ?? 'Unnamed place',
        address: p.formattedAddress ?? null,
        lat: p.location!.latitude!,
        lng: p.location!.longitude!,
        types: p.types ?? [],
        mapsUrl: p.googleMapsUri ?? null,
      }));
  }
}

/** Great-circle distance in metres. */
export function haversineMeters(lat1: number, lng1: number, lat2: number, lng2: number): number {
  const R = 6371000;
  const toRad = (d: number) => (d * Math.PI) / 180;
  const dLat = toRad(lat2 - lat1);
  const dLng = toRad(lng2 - lng1);
  const a = Math.sin(dLat / 2) ** 2 + Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLng / 2) ** 2;
  return 2 * R * Math.asin(Math.min(1, Math.sqrt(a)));
}
