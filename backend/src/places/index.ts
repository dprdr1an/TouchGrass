import type { PlacesConfig } from '../config.js';
import { DisabledPlacesProvider } from './disabled.js';
import { GooglePlacesProvider } from './google.js';
import type { PlacesProvider } from './provider.js';

export function createPlacesProvider(config: PlacesConfig): PlacesProvider {
  if (config.provider === 'google' && config.googleApiKey) {
    return new GooglePlacesProvider(config.googleApiKey, config.includedTypes);
  }
  return new DisabledPlacesProvider();
}

export type { Place, PlacesProvider } from './provider.js';
