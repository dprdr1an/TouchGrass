import type { PlacesConfig } from '../config.js';
import { DisabledPlacesProvider, MisconfiguredPlacesProvider } from './disabled.js';
import { GooglePlacesProvider } from './google.js';
import type { PlacesProvider } from './provider.js';

export function createPlacesProvider(config: PlacesConfig): PlacesProvider {
  if (config.provider === 'google') {
    // A missing or placeholder key never reaches Google: report "misconfigured" instead.
    return looksLikeGoogleApiKey(config.googleApiKey)
      ? new GooglePlacesProvider(config.googleApiKey as string, config.includedTypes)
      : new MisconfiguredPlacesProvider('google');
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
