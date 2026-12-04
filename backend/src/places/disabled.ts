import { Errors } from '../http/errors.js';
import type { PlacesProvider } from './provider.js';

/** Used when PLACES_PROVIDER=none (the default): the app shows its "not set up" state. */
export class DisabledPlacesProvider implements PlacesProvider {
  readonly name = 'none';
  readonly enabled = false;
  readonly unavailableReason = 'disabled' as const;
  readonly attribution = '';

  nearby(): never {
    throw Errors.placesDisabled();
  }

  search(): never {
    throw Errors.placesDisabled();
  }
}

/**
 * Used when PLACES_PROVIDER=google but GOOGLE_PLACES_API_KEY is empty or not shaped like a Google
 * API key (e.g. a placeholder). No request is ever sent to Google; searches answer 503
 * PLACES_MISCONFIGURED so the owner knows to add a real server key.
 */
export class MisconfiguredPlacesProvider implements PlacesProvider {
  readonly enabled = false;
  readonly unavailableReason = 'misconfigured' as const;
  readonly attribution = '';

  constructor(readonly name: string) {}

  nearby(): never {
    throw Errors.placesMisconfigured();
  }

  search(): never {
    throw Errors.placesMisconfigured();
  }
}
