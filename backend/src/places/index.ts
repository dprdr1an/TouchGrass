import type { PlacesConfig } from '../config.js';
import { DisabledPlacesProvider, MisconfiguredPlacesProvider } from './disabled.js';
import { GooglePlacesProvider } from './google.js';
import { OverpassPlacesProvider } from './overpass.js';
import type { PlacesProvider } from './provider.js';

export function createPlacesProvider(config: PlacesConfig): PlacesProvider {
  if (config.provider === 'google') {
    // A missing or placeholder key never reaches Google: report "misconfigured" instead.
    return looksLikeGoogleApiKey(config.googleApiKey)
      ? new GooglePlacesProvider(config.googleApiKey as string, config.includedTypes)
      : new MisconfiguredPlacesProvider('google');
  }
  if (config.provider === 'osm') {
    // Public Overpass instances ask apps to identify themselves; without a contact we don't call them.
    return config.overpass.contact
      ? new OverpassPlacesProvider({
          url: config.overpass.url,
          contact: config.overpass.contact,
          cacheTtlSeconds: config.overpass.cacheTtlSeconds,
          maxRequestsPerDay: config.overpass.maxRequestsPerDay,
          timeoutSeconds: config.overpass.timeoutSeconds,
        })
      : new MisconfiguredPlacesProvider('osm');
  }
  return new DisabledPlacesProvider();
}

/**
 * Google API keys are 39 characters starting with "AIza". A key that doesn't match (empty, or a
 * placeholder such as "your-key-here") is treated as misconfigured. The value is never logged.
 */
export function looksLikeGoogleApiKey(key: string | null): boolean {
  return key !== null && /^AIza[0-9A-Za-z_-]{35}$/.test(key);
}

export type { Place, PlacesProvider } from './provider.js';
