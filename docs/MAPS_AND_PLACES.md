# Maps and nearby places: provider comparison and setup

Nearby Places is a **convenience** screen: it helps people find a park or trail. It does **not** change quest check-ins, which stay on the honour system with no location check. The app and API build, run and pass their tests with **no provider credentials at all**. With no credentials, the screen explains that place search isn't set up and manual search shows the same message.

Facts below come from the providers' official pages as checked on 2026-12-04. Prices and free tiers change, so re-check the linked pages before you enable anything.

## Comparison

| | Google Maps Platform | Mapbox | Foursquare Places | OpenStreetMap (public servers) |
|---|---|---|---|---|
| **What it gives us** | Map SDK for Android plus Places API (New): Nearby Search and Text Search with a field mask | Maps SDK (per-MAU billing), plus Search/Geocoding APIs | Place search and details only, with no map of its own | Free map data. Public Nominatim (geocoding) and tile servers are run by volunteers. |
| **Mobile map cost** | Maps SDK for Android mobile usage is listed as unlimited ([usage and billing](https://developers.google.com/maps/documentation/android-sdk/usage-and-billing)). A key still needs a Cloud project with billing enabled. | Billed per monthly active user of the Maps SDK ([pricing](https://docs.mapbox.com/android/maps/guides/pricing/)) | n/a | Tile servers: heavy use, such as distributing an app, needs prior permission. Offline use is not allowed. ([tile policy](https://operations.osmfoundation.org/policies/tiles/)) |
| **Place search cost** | Nearby Search Pro and Text Search Pro: 5,000 free per month each, then $32 per 1,000 at the lowest volume tier ([pricing](https://developers.google.com/maps/billing-and-pricing/pricing), [categories](https://developers.google.com/maps/billing-and-pricing/pricing-categories)) | Billed per underlying Search/Geocoding API request ([mapbox.com/pricing](https://www.mapbox.com/pricing)) | Pro endpoints are pay-as-you-go per 1,000 calls. The free allowance is stated differently on different official pages (10,000 vs 500 calls), so check [pricing](https://foursquare.com/products/pricing/) before relying on it. | Public Nominatim: at most **1 request/second summed over all users**, a custom User-Agent is required, and no bulk use ([policy](https://operations.osmfoundation.org/policies/nominatim/)) |
| **Display and storage rules** | Places results shown on a map must be on a **Google map**. Without a map, show the Google logo. No caching of content except place IDs. ([Places policies](https://developers.google.com/maps/documentation/places/web-service/policies)) | Temporary geocoding results may not be stored permanently (permanent geocoding is a separate SKU) | Attribution required, and caching is limited by plan | OSM attribution required. Self-host or use a commercial OSM provider for app-scale traffic. |
| **Android setup** | `play-services-maps` from Google Maven. One Android-restricted key in `local.properties`. | SDK download needs a **secret** token with `Downloads:Read` in `gradle.properties`, plus a public token ([install](https://docs.mapbox.com/android/navigation/guides/get-started/install/)) | REST only, through our server | Third-party map library plus a tile provider |
| **Fit for Touch Grass** | **Best**: free mobile map, a good "park / hiking area" type filter, one vendor for map and places | Good maps, but a secret build-time token makes the student build harder | Needs a second vendor for the map | Fine for data, but the public servers forbid app-scale use; a hosted OSM provider costs money |

## Recommendation: Google Maps Platform (implemented)

- **Map:** the Maps SDK for Android, shown above the list only when the build has a Maps key.
- **Places:** Places API (New), called by **our backend**, never from the app:
  - The server key never ships in the APK.
  - We send a minimal field mask: id, name, address, location, types, Maps link.
  - The backend applies a per-user rate limit.
  - Results are returned with `cache-control: no-store` and are never stored. Only what the screen shows lives in memory while it is open.

The provider sits behind interfaces, so another one can be added without touching screens:
- **Backend:** `src/places/provider.ts` (`PlacesProvider`). Implementations: `google.ts`; `disabled.ts`, which answers 503 `PLACES_DISABLED`; and a fake used in tests.
- **Android:** `map/PlaceMapRenderer` (`GoogleMapRenderer`, or none) and `repo/PlacesRepository`.

## Setup (owner)

Nothing here is required to build or test. Without a real key, the screen says place search isn't set up and offers to open the search in the phone's own maps app instead.

A **real Google Cloud key and a billing account are owner requirements**. They can't be created or faked from the code.

**1. Server key** (makes search work). In the [Google Cloud console](https://console.cloud.google.com/):
1. Create or pick a project and **link a billing account** (Places API requires billing; Nearby/Text Search Pro include 5,000 free requests per month each).
2. Go to **APIs & Services → Library**, and **enable "Places API (New)"**. The legacy "Places API" is a different product.
3. Go to **APIs & Services → Credentials → Create credentials → API key**, then open the new key and set:
   - **API restrictions:** Restrict key → **Places API (New)** only.
   - **Application restrictions:** **IP addresses** → your server's public IP. When the API runs on your laptop, use your current public IP and update it if it changes. Never leave the key unrestricted.
4. In `backend/.env` (git-ignored), set:
   ```
   PLACES_PROVIDER=google
   GOOGLE_PLACES_API_KEY=<the 39-character key starting with AIza>
   ```
5. Restart the API: stop `npm run dev` and start it again.
6. Check it: `GET /api/v1/places/status` (signed in) should return `"enabled": true, "reason": null`.

**2. Android key** (optional; adds the map):
1. Create a **separate** key.
2. Restrict it to **Android apps**: package `com.touchgrass.app` plus your signing certificate's SHA-1 (debug and release separately).
3. Also restrict it to **Maps SDK for Android** only.
4. Add `MAPS_API_KEY=...` to `local.properties` (git-ignored) and rebuild. `BuildConfig.MAPS_ENABLED` becomes true.

Google recommends a separate, restricted key per app and platform ([security guidance](https://developers.google.com/maps/api-security-best-practices)). Never put the server key in the app or in `local.properties`, and never commit either key.

**Before release:**
- Replace the text "Google Maps" attribution on the list with the official Google Maps logo asset, following Google's attribution guidelines.
- Publish Terms of Use and a Privacy Policy that cover Google Maps use, as the Places policies require.

### What the app shows, and why

| Situation | Server answer | App shows |
|---|---|---|
| `PLACES_PROVIDER=none` (default) | `/places/status` → `reason: "disabled"`; searches → 503 `PLACES_DISABLED` | "Nearby search isn't set up on this server yet". Before asking for location, offers **Search in my maps app**. |
| `PLACES_PROVIDER=google` but the key is empty or a placeholder (not `AIza…`, 39 characters) | `reason: "misconfigured"`; searches → 503 `PLACES_MISCONFIGURED`. **No request is sent to Google.** The server logs a warning at startup (never the value). | "This server's places setup needs attention. There's nothing to change in the app", plus the maps-app fallback |
| Google rejects a well-formed key (invalid key, API not enabled, billing off, IP restriction) | Google 400/401/403 → 503 `PLACES_MISCONFIGURED`; the server logs a warning with the HTTP status only | Same as above |
| Google fails or times out (8 s) | 502 `PLACES_UPSTREAM_ERROR` | "The places service didn't respond", with **Try again** |
| Too many searches | 429 `RATE_LIMITED` (per user, `PLACES_RATE_LIMIT_PER_MINUTE`) | "Too many searches", with **Try again** |
| Phone can't reach the API | (no response) | The app's usual offline message, with **Try again** |
| Location permission denied | (no request sent) | A card explaining it. Manual search keeps working. After "don't ask again", it offers **Open settings**. |
| Location on but no fix | (no request sent) | "Could not get your location", with **Try again** |
| Nothing found | 200 with `items: []` | "No places found. Try another search." |

## Location, consent and retention

- **Permission:**
  - The app asks for `ACCESS_COARSE_LOCATION` (approximate) **only when the user taps "Use my location"**.
  - It never asks for fine or background location.
  - It takes **one** fix: a recent last-known location, or a single update with a 10-second timeout.
  - It does not draw the map's "my location" layer.
- **If permission is denied:** a card explains this, and manual search keeps working. After "don't ask again", the card offers **Open settings** instead.
- **In transit:**
  - Coordinates are rounded to 4 decimals (about 11 m) on the device.
  - They are sent once, over the API, for that search.
  - The server forwards them to the provider and **does not store or log them**: the request logger strips the query string from `/api/v1/places/*` URLs.
- **In the app:** the last fix is kept in memory only while Nearby Places is open, to bias text searches, and is discarded when the screen closes.
- **Nothing is persisted.** There is no location column in the database.
