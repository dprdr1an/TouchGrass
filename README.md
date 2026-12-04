# Touch Grass

Touch Grass turns screen time into real-life side quests. The project has two parts:

- **`app/`**: the Android app (Java + XML, minSdk 26, compile/target SDK 35). The screens, design and navigation are unchanged from the prototype. All data now comes from the API.
- **`backend/`**: a REST API (Node.js 22 + TypeScript, Fastify, PostgreSQL). It owns accounts, quests, XP, streaks, badges and notifications. See **[backend/README.md](backend/README.md)** for setup, the API reference, business rules and security notes. The machine-readable contract is [`backend/openapi.json`](backend/openapi.json).

Design decisions and their rationale are in [IMPLEMENTATION_ASSESSMENT.md](IMPLEMENTATION_ASSESSMENT.md).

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
│       │   └── util/         Formatting, icons, error messages
│       ├── debug/res/xml/    Debug-only network config (HTTP to your own computer)
│       ├── test/             JVM unit tests + real API fixtures (test/resources/api)
│       └── androidTest/      Espresso UI tests with fake repositories
└── backend/                  API, migrations, seed, tests, OpenAPI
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

`local.properties` is git-ignored, so URLs and machine paths never enter source control. Cleartext HTTP is only allowed in **debug** builds, and only to `10.0.2.2`, `localhost` and `127.0.0.1` (`app/src/debug/res/xml/network_security_config.xml`). Release builds are HTTPS-only.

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
- **Privacy:** the birthday on Sign Up is only checked on the device (13+) and is **never sent**. "Delete account" (Profile) permanently removes the account on the server.

## Tests

| What | Command | Where it runs |
|---|---|---|
| Backend: typecheck + lint + 112 tests on a real PostgreSQL | `cd backend && npm run check` | Anywhere with Node 22 (no Docker needed) |
| Android JVM unit tests (JSON mapping against real API fixtures, token refresh, session, filters, time formatting) | `./gradlew testDebugUnitTest` | Android Studio / Gradle |
| Android UI tests with fake repositories (auth errors, empty/error/retry states, accept → check-in, session restore) | `./gradlew connectedDebugAndroidTest` | Emulator or device |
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
8. **Log out:** Profile → Log out → Welcome. Reopening the app shows Welcome (the session was revoked).

## Known limitations

- Check-ins use the honour system: no location check or geofence.
- Quest photos are bundled (one demo photo). There is no remote image hosting.
- No push notifications or timed reminders; notifications are created by server events.
- Lists fetch up to 50 items per request; there is no infinite scroll.
- Rate limiting is per API instance (fine for one server).

## Submitting for MCO

Use **File → Manage IDE Settings → Export to Zip File** (as the course instructions say) from the project root. Before exporting, delete `backend/node_modules/`, `backend/.pgdata/` and `backend/dist/` if they exist, so the zip stays small; `npm install` restores them. Never include `backend/.env`: it holds your local signing key.
