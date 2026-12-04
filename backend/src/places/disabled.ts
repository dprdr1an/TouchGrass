import { Errors } from '../http/errors.js';
import type { PlacesProvider } from './provider.js';

/** Used when PLACES_PROVIDER=none (the default): the app shows its manual fallback. */
export class DisabledPlacesProvider implements PlacesProvider {
  readonly name = 'none';
  readonly attribution = '';

  nearby(): never {
    throw Errors.placesDisabled();
  }

  search(): never {
    throw Errors.placesDisabled();
  }
}
