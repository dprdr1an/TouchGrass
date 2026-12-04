# Touch Grass

Touch Grass turns screen time into real-life side quests. The project has two parts:

- **`app/`**: the Android app (Java + XML, minSdk 26, compile/target SDK 35). The screens, design and navigation are unchanged from the prototype. All data now comes from the API.
- **`backend/`**: a REST API (Node.js 22 + TypeScript, Fastify, PostgreSQL). It owns accounts, quests, XP, streaks, badges and notifications. See **[backend/README.md](backend/README.md)** for setup, the API reference, business rules and security notes. The machine-readable contract is [`backend/openapi.json`](backend/openapi.json).

Design decisions and their rationale are in [IMPLEMENTATION_ASSESSMENT.md](IMPLEMENTATION_ASSESSMENT.md). The maps/places provider comparison, key setup and location policy are in [docs/MAPS_AND_PLACES.md](docs/MAPS_AND_PLACES.md).

**Progress, Community Challenges and Nearby Places** are reached from new shortcut cards on Home, a link on Profile and a link on Explore. The bottom tabs are unchanged.
- **Your Progress:** weekly outdoor time vs. goal (ring), a Mon–Sun chart with a text summary, an opt-in **self-reported outdoor timer**, badge progress and your recent journey.
- **Community Challenges:** Active/Joined tabs, detail, join/leave. Counts and progress come from real records.
- **Nearby Places:** a free OpenStreetMap map (MapLibre + OpenFreeMap, **no API key**) with **Search this area**, name search within the map, selectable markers and an accessible result list, plus optional "Use my location" (asks for approximate location only on tap).
  - Place search uses OpenStreetMap data through the public Overpass API (`PLACES_PROVIDER=osm`, no key; set `OSM_CONTACT`). Google Places remains available as an alternative (`google`), with results only ever shown on a Google map or as a list.
  - When search isn't set up (or needs attention), it says so up front and offers to search in the phone's maps app instead. It never asks for location in that case.

**Quest images:** every seeded quest has its own original illustration, drawn from code in [tools/quest-art](tools/quest-art/README.md).
- The API sends only a provider-neutral `imageKey` (for example `stargazing`). The app maps it to a bundled WebP, and unknown keys get a neutral fallback.
- The images appear on Home, Explore, My Quests and quest detail.

```
TouchGrass/
├── app/                      Android app
│   └── src/
│       ├── main/java/com/touchgrass/app/
│       │   ├── api/          HTTP client, JSON → model mapping, ApiException
│       │   ├── session/      SessionManager (single-flight refresh), Keystore-encrypted TokenStore
│       │   ├── repo/         Repository interfaces + API-backed implementations
│       │   ├── async/        Background tasks delivered on the main thread, cancellable per screen
│       │   ├── model/        Immutable app models (views only see these)
│       │   ├── data/         FilterState (Explore filters ↔ API query)
│       │   ├── ui/           Activities, fragments, StateView (loading/empty/error)
│       │   ├── adapter/      RecyclerView adapters
│       │   ├── view/         Custom views: goal ring, weekly bar chart
│       │   ├── location/     One-shot foreground location + permission outcome logic
│       │   ├── map/          Map renderers: MapLibre + OpenFreeMap (OSM), Google (Google Places only)
│       │   └── util/         Formatting, icons, error messages, place links
│       ├── debug/res/xml/    Debug-only network config (HTTP to your own computer)
│       ├── test/             JVM unit tests + real API fixtures (test/resources/api)
│       └── androidTest/      Espresso UI tests with fake repositories
├── backend/                  API, migrations, seed, tests, OpenAPI
└── docs/MAPS_AND_PLACES.md   Provider comparison, key setup, location and retention
```

## Run the whole thing locally

**1. Start the API.** Full details are in [backend/README.md](backend/README.md#quick-start).

```bash
cd backend
npm install
npm run keys:dev
npm run db:dev                       # leave running (or: docker compose up -d db)
npm run db:migrate && SEED_ALLOW=true npm run db:seed
npm run dev                          # http://localhost:8080
```

**2. Run the app.** Open the project root in Android Studio and run the `app` configuration.

| Device | What to do |
|---|---|
| Emulator | Nothing. Debug builds call `http://10.0.2.2:8080/`, the emulator's alias for your computer. |
| Phone over USB | Run `adb reverse tcp:8080 tcp:8080`, then add `touchgrass.apiBaseUrl=http://localhost:8080/` to `local.properties` and re-run. |
| Release build | Set `touchgrass.releaseApiBaseUrl=https://your-api.example.com/` in `local.properties`. The build **fails** unless it is `https://`. |

**3. Optional: maps and place search.** Not needed to build, run or test.
- **Free (no keys):** in `backend/.env` set `PLACES_PROVIDER=osm` and `OSM_CONTACT=<your email or project URL>` (Overpass's usage policy asks apps to identify a contact), then restart the API. The app's map needs no setup. Optional: `touchgrass.mapStyleUrl` / `touchgrass.mapDefaultLat` / `touchgrass.mapDefaultLng` in `local.properties`.
- **Google instead (billing account):** `PLACES_PROVIDER=google` and a **server** key `GOOGLE_PLACES_API_KEY=...` in `backend/.env` (restrict it to your server's IPs and to Places API (New)). For a Google map, add a **separate Android** key `MAPS_API_KEY=...` to `local.properties` (restrict it to package `com.touchgrass.app` plus your SHA-1, and to Maps SDK for Android). Never swap the two keys, and never commit either one.
- Details, terms and limits: [docs/MAPS_AND_PLACES.md](docs/MAPS_AND_PLACES.md).

`local.properties` is git-ignored, so URLs, keys and machine paths never enter source control. Cleartext HTTP is only allowed in **debug** builds, and only to `10.0.2.2`, `localhost` and `127.0.0.1` (`app/src/debug/res/xml/network_security_config.xml`). Release builds are HTTPS-only.

## How the app talks to the API

- **Sessions:**
  - Login and registration return a 15-minute access token, kept in memory only, and a rotating 30-day refresh token. The refresh token is stored encrypted with an AES-256-GCM key in the **Android Keystore**.
  - Passwords are never stored.
  - On launch, a stored refresh token restores the session.
  - A 401 triggers exactly one refresh, even with many requests in flight, then a retry.
  - If the server rejects the session, it is cleared and the app returns to Welcome.
- **Threading:** every request runs off the main thread. Screens cancel their pending work when they're destroyed, so late results never touch a dead view.
- **States:** every data screen has loading, empty and retryable-error states (`ui/StateView`, `layout/view_state.xml`). Mutations (accept, check-in, read, logout, delete) disable their button while running, so double taps can't double-submit.
- **No mock fallback:** there is no demo data in the app. If the API is unreachable you see "Can't reach Touch Grass" with **Try again**, never fake content.
- **No offline cache** (v1 decision): the server is the source of truth, and check-ins are never queued offline.
- **Filters:** the Filters screen edits a draft. **Show N quests** displays the server's count for that draft, and back discards it.
- **Location:**
  - `ACCESS_COARSE_LOCATION` is requested only when you tap "Use my location" on Nearby Places.
  - The app takes one fix, sends it once (rounded to about 11 m) and never stores it.
  - There is no background or fine location.
  - If you deny the permission, manual search still works.
- **Outdoor time is self-reported:** it comes only from the start/stop timer on Your Progress, never from quests or XP.
- **Privacy:** the birthday on Sign Up is only checked on the device (13+) and is **never sent**. "Delete account" (Profile) permanently removes the account on the server.

## Tests

| What | Command | Where it runs |
|---|---|---|
| Backend: typecheck + lint + 186 tests on a real PostgreSQL (Overpass is always mocked) | `cd backend && npm run check` | Anywhere with Node 22 (no Docker needed) |
| Android JVM unit tests (JSON mapping against real API fixtures incl. progress/challenges/places, repositories, token refresh, session, filters, time and progress formatting, permission outcomes, map renderer choice, map areas, marker mapping, place links) | `./gradlew testDebugUnitTest` | Android Studio / Gradle |
| Android UI tests with fake repositories (auth errors, empty/error/retry states, accept → check-in, session restore, outdoor timer, challenge join/leave, permission-denied fallback, places not configured, Search this area, marker/list selection, busy/timeout states, map lifecycle with a fake map) | `./gradlew connectedDebugAndroidTest` | Emulator or device |
| Android lint | `./gradlew lintDebug` | Android Studio / Gradle |
| Refresh the shared API fixtures after an API change | `cd backend && EXPORT_ANDROID_FIXTURES=1 npx vitest run test/android-fixtures.test.ts` | Node |

`backend/test/android-fixtures.test.ts` fails if the API's response shape drifts from the fixtures the Android tests parse. `backend/test/contract.test.ts` validates every response against `openapi.json`.

## Manual smoke test (full flow)

With the API running (fresh seed) and the app on an emulator:

1. **Register:** Get Started → fill in the form (birthday 13+ years ago) → Create Account → Home says "Hey, *name*!", Level 1, 0 / 1,000 XP.
2. **Restart:** swipe the app away and reopen it. Home loads without signing in.
3. **Browse:** Explore → tap a category chip and type in search; the count updates. Open Filters, change options and watch "Show N quests" update. Press Back (nothing changes), then reopen and tap Show N quests (the filters apply).
4. **Accept:** open a quest → Accept Quest → the button becomes **Check In**, and Deadline shows your real due time.
5. **Check in:** tap Check In → the dialog shows **+XP** and "New badge: First Step".
6. **Verify:**
   - Home shows the new XP, a 1-day streak and the next Up Next quest.
   - My Quests → Completed lists the quest.
   - Profile shows Quests = 1 and the Recent win.
   - Achievements shows First Step unlocked.
   - The bell has a dot; Notifications lists "Quest complete" and "New badge unlocked!". Mark all read clears the dot.
7. **Errors:** stop the API and switch tabs → "Can't reach Touch Grass" with Try again. Start the API and tap Try again.
8. **Progress:** Home → **Your Progress** → 0m of 2h goal. Tap **Start outdoor timer**, wait a minute, tap **Stop and log time** → a toast shows the minutes; the ring, chart, text summary and Your journey update.
9. **Challenges:** Home → **Challenges** → Active lists the running seeded challenges with "0 joined". Open one → **Join challenge** → "1 joined" and Your progress 0 / 5. Joined tab lists it. **Leave challenge** → confirm → back to "0 joined".
10. **Nearby places (no key):** Explore → **Find parks and trails near you**.
    - It says right away that nearby search isn't set up on this server (or needs attention, if `.env` has a placeholder key).
    - **Use my location** is hidden, and **Search in my maps app** opens your maps app.
    - **Free OpenStreetMap mode:** set `PLACES_PROVIDER=osm` and a real `OSM_CONTACT` in `backend/.env`, restart the API, reopen the screen. The map appears with the OpenFreeMap credit line. Pan to a park area → **Search this area** → markers and a list with "© OpenStreetMap contributors". Tap a marker or a card → both highlight. **Use my location** → deny → a card explains, and **Search this area** still works.
    - With Google instead (see [docs/MAPS_AND_PLACES.md](docs/MAPS_AND_PLACES.md#google-setup-owner)), results show "Google Maps" attribution, on a Google map only if `MAPS_API_KEY` is set.
11. **Log out:** Profile → Log out → Welcome. Reopening the app shows Welcome (the session was revoked).

## Known limitations

- Check-ins use the honour system: no location check or geofence.
- Quest photos are bundled (one demo photo). There is no remote image hosting.
- No push notifications or timed reminders; notifications are created by server events.
- Lists fetch up to 50 items per request; there is no infinite scroll.
- Rate limiting is per API instance (fine for one server).
- Outdoor time is self-reported (honour system, like check-ins). Challenge cover art still reuses the two older bundled images.
- After updating, re-run the seed (`SEED_ALLOW=true npm run db:seed`) so existing databases get the new quest image keys. Until then, quests show the fallback image.
- Nearby Places in Google mode shows the text "Google Maps" as attribution. Before release, swap in Google's logo asset.
- The free OpenStreetMap mode relies on shared public services (OpenFreeMap tiles, the public Overpass API) with no availability guarantee and a small daily budget (100 Overpass requests/day by default, cached for an hour). For real traffic, self-host or use a paid provider.

## Open question for the owner

The existing Profile **Offline** stat (decision D5) is still estimated from the durations of completed quests. The new brief says outdoor time must not be inferred from quests, so Your Progress uses only the self-reported timer and never this stat. The Profile stat was left unchanged rather than altered unilaterally. Options:
- relabel it (for example "Quest hours");
- switch it to self-reported session hours;
- remove it.

## Submitting for MCO

Use **File → Manage IDE Settings → Export to Zip File** (as the course instructions say) from the project root. Before exporting, delete `backend/node_modules/`, `backend/.pgdata/` and `backend/dist/` if they exist, so the zip stays small; `npm install` restores them. Never include `backend/.env`: it holds your local signing key.
