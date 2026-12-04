import { Errors } from '../http/errors.js';
import type { PlacesProvider } from './provider.js';

/** Used when PLACES_PROVIDER=none (the default): the app shows its "not set up" state. */
export class DisabledPlacesProvider implements PlacesProvider {
  readonly name = 'none';
  readonly enabled = false;
  readonly unavailableReason = 'disabled' as const;
  readonly attribution = '';
  readonly attributionUrl = null;
  readonly requiresArea = false;

  nearby(): never {
    throw Errors.placesDisabled();
  }

  search(): never {
    throw Errors.placesDisabled();
  }

  area(): never {
    throw Errors.placesDisabled();
  }
}

/**
 * Used when a provider is selected but can't be used safely: PLACES_PROVIDER=google with an empty
 * or placeholder GOOGLE_PLACES_API_KEY, or PLACES_PROVIDER=osm without OSM_CONTACT. No request is
 * ever sent upstream; searches answer 503 PLACES_MISCONFIGURED so the owner knows what to fix.
 */
export class MisconfiguredPlacesProvider implements PlacesProvider {
  readonly enabled = false;
  readonly unavailableReason = 'misconfigured' as const;
  readonly attribution = '';
  readonly attributionUrl = null;
  readonly requiresArea: boolean;

  constructor(readonly name: string) {
    this.requiresArea = name === 'osm';
  }

  nearby(): never {
    throw Errors.placesMisconfigured();
  }

  search(): never {
    throw Errors.placesMisconfigured();
  }

  area(): never {
    throw Errors.placesMisconfigured();
  }
}
