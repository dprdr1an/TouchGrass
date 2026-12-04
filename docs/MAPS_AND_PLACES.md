# Maps and nearby places: providers, setup and terms

Nearby Places is a **convenience** screen: it helps people find a park, trail or beach. It does **not** change quest check-ins, which stay on the honour system with no location check. The app and API build, run and pass their tests with **no provider credentials at all**.

There are three server settings (`PLACES_PROVIDER` in `backend/.env`):

| `PLACES_PROVIDER` | Place search | Map drawn in the app | Keys / accounts needed | Cost |
|---|---|---|---|---|
| **`osm`** (default in `.env.example`) | OpenStreetMap data through the public **Overpass API**, called by our server | **MapLibre Native** with **OpenFreeMap** tiles | **None.** Only `OSM_CONTACT` (your email or project URL) | Free, on shared volunteer/donation-run services with no availability guarantee |
| `google` | Google **Places API (New)**, called by our server | **Google map** only, and only when the build has `MAPS_API_KEY`; otherwise a list | Server key + billing account; optional Android Maps key | Free monthly allowance, then paid |
| `none` | Off (`503 PLACES_DISABLED`) | None | None | Free |

The renderer is picked from the provider the server reports (`map/MapRenderers.choose`), never from user input:
- OpenStreetMap results → MapLibre + OpenFreeMap.
- Google results → a Google map, or **list only** without `MAPS_API_KEY`. Google results are **never** drawn on the OpenFreeMap map.
- `none` → no map; the screen offers the phone's own maps app.

Facts below were checked against the providers' own pages on **2026-12-04**. Terms, limits and prices change: re-check the linked pages before you rely on them.

## Option 1: free OpenStreetMap map and places (implemented, recommended)

### Turn it on

In `backend/.env` (git-ignored; never commit it):

```
PLACES_PROVIDER=osm
OSM_CONTACT=you@your-domain.example   # ← your real email address or project URL
```

Then restart the API (`npm run dev`). `GET /api/v1/places/status` (signed in) should return `"enabled": true, "provider": "osm", "requiresArea": true, "reason": null`.

**`OSM_CONTACT` is required.** Overpass asks every app to identify itself so its operators can contact you. While the value is empty or still the `.env.example` placeholder, the server reports `reason: "misconfigured"`, logs a warning at startup (never the value), and **sends no request to Overpass**. The app then says the places setup needs attention.

No Android setup is needed: the map style URL is built in.

### Map: MapLibre Native + OpenFreeMap

- **Library:** `org.maplibre.gl:android-sdk:11.13.5` (OpenGL ES; minSdk 21, compiled against SDK 34). It works with this project's AGP 8.10.1, compileSdk 35, Java 11 and minSdk 26. Newer 13.x releases default to Vulkan and pull in Kotlin 2.2, so they were not chosen.
- **Style:** `https://tiles.openfreemap.org/styles/liberty` (OpenFreeMap's public instance).
- **Terms:** OpenFreeMap's public instance is free, with no stated limits on map views or requests, and no registration, API keys or cookies. The service is provided "as-is" with no warranties, its terms may change at any time, and it is funded by donations. Treat it as best-effort. ([openfreemap.org](https://openfreemap.org), [Terms of Service](https://openfreemap.org/tos/))
- **Attribution:** required. MapLibre adds OpenFreeMap's attribution automatically from the style, and the app keeps MapLibre's attribution button and logo **enabled**. The screen also shows a permanent line under the map: *"OpenFreeMap © OpenMapTiles · Data © OpenStreetMap contributors"*. Tapping it opens <https://www.openstreetmap.org/copyright>.
- **Never `tile.openstreetmap.org`.** The OpenStreetMap Foundation's tile servers are not for app-scale use: heavy use such as distributing an app needs prior permission, and offline/bulk use is forbidden ([tile usage policy](https://operations.osmfoundation.org/policies/tiles/)). The Gradle build refuses a style URL containing `tile.openstreetmap.org`.
- **Change the map** without code changes, in `local.properties` (git-ignored):
  ```
  touchgrass.mapStyleUrl=https://tiles.openfreemap.org/styles/bright   # any https MapLibre style
  touchgrass.mapDefaultLat=14.5648                                    # where the map opens
  touchgrass.mapDefaultLng=120.9932
  ```
  If you outgrow the public instance, self-host OpenFreeMap or use a commercial vector-tile host, and point `touchgrass.mapStyleUrl` at it. Keep that provider's attribution visible.

### Place search: Overpass API

- **Endpoint:** `OVERPASS_URL`, default `https://overpass-api.de/api/interpreter` (the main instance, run by FOSSGIS). Must be `https://`.
- **Policy (main instance):**
  - Fewer than about **10,000 queries and 1 GB per day** is fine for one-off use.
  - For something that uses Overpass **regularly**, divide by 100: about **100 queries and 10 MB per day**.
  - For an app, the count is the **sum over all your users**.
  - Requests must carry a User-Agent or Referer that **uniquely identifies the app**.
  ([Overpass API wiki](https://wiki.openstreetmap.org/wiki/Overpass_API), [user's manual: commons](https://dev.overpass-api.de/overpass-doc/en/preface/commons.html))
- It is a shared public service with **no availability guarantee**: expect "busy" answers at peak times. For more traffic, run your own Overpass instance (or use a paid one) and set `OVERPASS_URL`.

**How the server stays inside that policy** (`backend/src/places/overpass.ts`):

| Safeguard | Setting / value |
|---|---|
| Identifying User-Agent | `TouchGrass/2.0 (outdoor quest app; contact: <OSM_CONTACT>)` |
| Server-wide daily budget (all users, resets 00:00 UTC). When used up: `503 PLACES_BUSY` with `Retry-After` | `OVERPASS_MAX_REQUESTS_PER_DAY`, default **100** |
| Cache of identical searches | `OVERPASS_CACHE_TTL_SECONDS`, default **3600** (1 h), at most 200 entries (LRU) |
| One request to Overpass at a time; at most 4 waiting, more get `PLACES_BUSY` | fixed |
| Backoff after 429/503/504 or an Overpass "too busy" remark: 30 s, doubling to 10 min, honouring `Retry-After` | fixed |
| Query time limit (sent as `[timeout:…]` and enforced locally) | `OVERPASS_TIMEOUT_SECONDS`, default 25 |
| Memory limit sent to Overpass / response body limit | `[maxsize:64 MiB]` / 2 MB |
| Result count | `out … 60`; the API returns at most 30 for an area, 20 for nearby |
| Search area | radius ≤ 10 km; visible-area box ≤ 0.25° per side (≈ 28 km) |
| Per-user rate limit on `/places/*` | `PLACES_RATE_LIMIT_PER_MINUTE`, default 30 |
| No fan-out | Only `OVERPASS_URL` is ever called. No parallel or fallback requests to other public instances. |
| App behaviour | The app never retries on its own: after an error the user taps **Try again**. |

**Cache key:** the search scope, rounded, plus the lower-cased name filter. Nearby searches use `lat,lng` rounded to 3 decimals (≈ 110 m) plus the radius. Area searches use the box rounded to 4 decimals. The key lives only in server memory for the TTL, is never written to disk or logs, and is dropped on restart.

**What is searched:** named, publicly accessible (`access` not `private`/`no`) nodes, ways and relations tagged as:
- parks, gardens and nature reserves: `leisure=park|garden|nature_reserve`
- national parks: `boundary=national_park`
- trailheads: `highway=trailhead`
- hiking routes: `route=hiking`
- beaches: `natural=beach`
- campgrounds and picnic sites: `tourism=camp_site|picnic_site`

Ways and relations are returned with their **centre** point (`out center`). A name filter is a case-insensitive regex. The user's text is first restricted to letters, digits, spaces and `' ’ . - & ,` (2–60 characters), then regex-escaped and string-escaped, so it can't change the query.

**Search needs an area.** Overpass can't look up a name worldwide without coordinates, and the app doesn't pretend it can:
- **Search this area** (button over the map) searches the visible map. No location permission is needed: pan and zoom anywhere.
- Typing a name searches **within the visible map**.
- **Use my location** (optional) searches within 5 km of one approximate fix.
- Without an area or a point the API answers `400 PLACES_AREA_REQUIRED`. An area that's too big gives `400 PLACES_AREA_TOO_LARGE` (the app asks you to zoom in before sending it).

### OpenStreetMap licence and attribution

OpenStreetMap data is © OpenStreetMap contributors and licensed under the **Open Database License (ODbL)**. Wherever it is shown you must credit "© OpenStreetMap contributors" and make clear the data is under the ODbL, for example by linking to <https://www.openstreetmap.org/copyright> ([copyright and licence](https://www.openstreetmap.org/copyright), [attribution guidelines](https://osmfoundation.org/wiki/Licence/Attribution_Guidelines)).

In Touch Grass:
- The API returns `attribution: "© OpenStreetMap contributors"` and `attributionUrl: "https://www.openstreetmap.org/copyright"` with every OSM response. The app shows that line under the results list, and tapping it opens the copyright page.
- The map credit line and MapLibre's attribution button stay visible over the map.
- Results are cached only briefly in server memory and are not stored in the database. If you ever build a stored database from OSM data and share it publicly, the ODbL's share-alike terms apply to that database.

## Option 2: Google Maps Platform (kept; needs billing)

- **Map:** Maps SDK for Android, shown only when the build has `MAPS_API_KEY`. Mobile map usage is listed as unlimited, but a key needs a Cloud project with billing ([usage and billing](https://developers.google.com/maps/documentation/android-sdk/usage-and-billing)).
- **Search:** Places API (New), Nearby Search and Text Search, called by **our backend** with a minimal field mask (id, name, address, location, types, Maps link). Nearby/Text Search Pro include 5,000 free requests per month each, then a per-1,000 charge ([pricing](https://developers.google.com/maps/billing-and-pricing/pricing)).
- **Display rules:**
  - Places API results shown on a map **must be on a Google map**. It is prohibited to show them on a non-Google map ([Places API policies](https://developers.google.com/maps/documentation/places/web-service/policies)).
  - Without a map, show the Google logo with the data.
  - No caching except place IDs.
  - The app follows this: Google results use `GoogleMapRenderer`, or a list when there's no Maps key, and never the OpenFreeMap map. Area search with Google uses the visible box as a `locationRestriction`.
- **EEA billing accounts:** for customers in the European Economic Area, Google's terms say Places content (other than latitude, longitude and place ID) must not be used **with any map**, including a Google map ([EEA adjustments](https://developers.google.com/maps/comms/eea/places)). If that applies to you, leave `MAPS_API_KEY` unset so Google results show as a list only, or use `osm`.

### Google setup (owner)

A real Google Cloud key and a billing account are **owner requirements**. They can't be created or faked from the code.

**1. Server key** (makes search work). In the [Google Cloud console](https://console.cloud.google.com/):
1. Create or pick a project and **link a billing account**.
2. **APIs & Services → Library → enable "Places API (New)"**. The legacy "Places API" is a different product.
3. **APIs & Services → Credentials → Create credentials → API key**, then restrict it:
   - **API restrictions:** Places API (New) only.
   - **Application restrictions:** IP addresses → your server's public IP.
4. In `backend/.env`: `PLACES_PROVIDER=google` and `GOOGLE_PLACES_API_KEY=<the 39-character key starting with AIza>`. Restart the API.

**2. Android key** (optional; adds the Google map):
1. Create a **separate** key restricted to **Android apps**: package `com.touchgrass.app` plus your signing SHA-1.
2. Restrict it to **Maps SDK for Android** only.
3. Put `MAPS_API_KEY=...` in `local.properties` (git-ignored) and rebuild.

Never put the server key in the app or in `local.properties`, and never commit either key ([security guidance](https://developers.google.com/maps/api-security-best-practices)). Before release:
- Replace the text "Google Maps" attribution with Google's logo asset.
- Publish Terms of Use and a Privacy Policy that cover Google Maps use.

## Switching providers

1. Edit `PLACES_PROVIDER` (and that provider's settings) in `backend/.env`.
2. Restart the API.
3. Reopen Nearby Places. The app asks `/places/status` each time and picks the allowed map itself; no app rebuild is needed.

Google keys and `OSM_CONTACT` are independent. Setting one never affects the other, and unused ones can stay empty.

## What the app shows, and why

| Situation | Server answer | App shows |
|---|---|---|
| `PLACES_PROVIDER=none` | `/places/status` → `reason: "disabled"`; searches → 503 `PLACES_DISABLED` | "Nearby search isn't set up on this server yet", plus **Search in my maps app**. Never asks for location. |
| `osm` without a real `OSM_CONTACT`, or `google` without a usable key | `reason: "misconfigured"`; searches → 503 `PLACES_MISCONFIGURED`. **No provider request is sent.** | "This server's places setup needs attention. There's nothing to change in the app", plus the maps-app fallback |
| Google rejects a well-formed key | 503 `PLACES_MISCONFIGURED` (server logs the HTTP status only) | Same as above |
| Overpass overloaded (429/503/504 or a "too busy"/"rate_limited" remark), in backoff, queue full, or daily budget used up | 503 `PLACES_BUSY` with `Retry-After` | "The free OpenStreetMap search service is busy right now…", with **Try again** (manual only) |
| Overpass query timed out | 504 `PLACES_TIMEOUT` | "The search took too long. Zoom in…", with **Try again** |
| Provider failed or sent something unreadable (malformed JSON, missing `elements`, oversized body) | 502 `PLACES_UPSTREAM_ERROR` | "The places service didn't respond", with **Try again** |
| Area too big | 400 `PLACES_AREA_TOO_LARGE` (the app checks first) | "Zoom in a little…" |
| OSM search with no area or point | 400 `PLACES_AREA_REQUIRED` | "Move the map…, then tap Search this area" |
| Too many searches | 429 `RATE_LIMITED` | "Too many searches", with **Try again** |
| Phone can't reach the API | (no response) | The usual offline message, with **Try again** |
| Location permission denied | (no request sent) | A card explaining it. Map panning, **Search this area** and name search keep working. |
| Nothing found | 200 with `items: []` | "No places found. Try another search." |

Selecting a result (tapping a list card or a marker) highlights both and centres the map on it. TalkBack announces the name and address. **Open** hands the place to the phone's maps app: Google results use their Google Maps link, and OpenStreetMap results use a `geo:` link with the coordinates.

## Location, consent and retention

- **Permission:**
  - The app asks for `ACCESS_COARSE_LOCATION` (approximate) **only when the user taps "Use my location"**.
  - It never asks for fine or background location.
  - It takes **one** fix: a recent last-known location, or a single update with a 10-second timeout.
  - There is no "my location" layer and no tracking.
- **If permission is denied:** a card explains this. The map, **Search this area** and name search keep working.
- **In transit:**
  - Coordinates (a fix or the visible box) are rounded to 4 decimals (≈ 11 m) on the device.
  - The server forwards them to the provider for that one search and **does not store or log them**: the request logger strips the query string from `/api/v1/places*` URLs, and error logs never include coordinates.
  - The Overpass cache key uses rounded coordinates and lives only in memory for the cache TTL.
- **In the app:** the last fix is kept in memory only while Nearby Places is open, and is discarded when the screen closes.
- **Nothing is persisted.** There is no location column in the database.
