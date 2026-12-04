# Touch Grass API

REST backend for the Touch Grass Android app: Node.js 22 + TypeScript, Fastify 5, PostgreSQL (17 in dev/test), Kysely.
The machine-readable contract is **[`openapi.json`](openapi.json)**, generated from the route schemas. In development it is also served at `http://localhost:8080/docs`.

- [Quick start](#quick-start)
- [Configuration](#configuration)
- [Database: migrations and seed](#database-migrations-and-seed)
- [Tests and quality gates](#tests-and-quality-gates)
- [API reference](#api-reference)
- [Business rules](#business-rules)
- [Security, privacy and retention](#security-privacy-and-retention)
- [Production checklist](#production-checklist)

---

## Quick start

Prerequisites: **Node.js ≥ 22.12** and npm. Docker is optional.

```bash
cd backend
npm install
npm run keys:dev                 # creates .env from .env.example + a fresh Ed25519 dev signing key
npm run db:dev                   # terminal 1: local PostgreSQL on :5433 (no Docker needed; data in .pgdata/)
#   or: docker compose up -d db  # same port and credentials, if you prefer Docker
npm run db:migrate               # terminal 2: create/upgrade the schema
SEED_ALLOW=true npm run db:seed  # load the demo quest + badge catalog (idempotent, no users)
npm run dev                      # API on http://localhost:8080 (auto-reload)
```

Check it: `curl http://localhost:8080/health` → `{"status":"ok","database":"ok"}`.

Stop: Ctrl+C in each terminal (or `docker compose down`). To reset the dev database, stop `db:dev` and delete `.pgdata/`.

### Connecting the Android app

| Where the app runs | Base URL | Notes |
|---|---|---|
| Android **emulator** | `http://10.0.2.2:8080/` (debug default) | `10.0.2.2` is the emulator's alias for your computer. |
| **Physical device** over USB | `http://localhost:8080/` | Run `adb reverse tcp:8080 tcp:8080` once per connection. Set `touchgrass.apiBaseUrl=http://localhost:8080/` in `local.properties`. |
| Physical device over Wi-Fi | not supported in debug | It would need cleartext HTTP to a LAN IP. Use `adb reverse`, or put the API behind HTTPS. |
| Release builds | must be `https://…` | The Gradle build fails if a release base URL isn't HTTPS. |

---

## Configuration

All configuration comes from environment variables. `.env` is loaded in development and is git-ignored. See [`.env.example`](.env.example).

| Variable | Required | Default | Meaning |
|---|---|---|---|
| `NODE_ENV` | | `development` | `development`, `test` or `production` |
| `HOST` / `PORT` | | `0.0.0.0` / `8080` | Listen address |
| `LOG_LEVEL` | | `info` | pino level. Secrets are always redacted. |
| `DATABASE_URL` | **yes** | | `postgres://user:pass@host:port/db` |
| `JWT_PRIVATE_KEY` | **yes** | | Ed25519 PKCS#8 PEM (one line with `\n` escapes is fine) |
| `JWT_ISSUER` | prod | `touchgrass-api-dev` | `iss` claim |
| `JWT_AUDIENCE` | prod | `touchgrass-android` | `aud` claim |
| `ACCESS_TOKEN_TTL` | | `15m` | Max `1h` |
| `REFRESH_TOKEN_TTL` | | `30d` | Refresh token lifetime |
| `AUTH_RATE_LIMIT_PER_MINUTE` | | `10` | Per-IP limit on register/login/refresh/delete-account |
| `TRUST_PROXY` | | `false` | `true` only behind a trusted reverse proxy (client IP from `X-Forwarded-For`) |
| `SEED_ALLOW` | | `false` | The seed command refuses to run unless `true`. It always refuses in production. |
| `TEST_DATABASE_URL` | | | Tests use this server, which needs CREATE DATABASE rights, instead of a throwaway embedded PostgreSQL |
| `PLACES_PROVIDER` | | `none` (`.env.example`: `osm`) | `osm` (free OpenStreetMap data via Overpass, no key), `google` (Places API (New), needs a key), or `none` (nearby search off: `/places/*` answer 503 `PLACES_DISABLED`) |
| `OSM_CONTACT` | if `osm` | | Your email address or project URL, sent in the Overpass User-Agent as its policy asks. Empty or the `.env.example` placeholder → search reports "misconfigured" and Overpass is never called. |
| `OVERPASS_URL` | | `https://overpass-api.de/api/interpreter` | Overpass endpoint (https only). Only this one URL is ever called. |
| `OVERPASS_CACHE_TTL_SECONDS` | | `3600` | In-memory cache of identical searches (0–86400; 0 = off) |
| `OVERPASS_MAX_REQUESTS_PER_DAY` | | `100` | Server-wide daily Overpass budget, all users together (1–10000; resets 00:00 UTC) |
| `OVERPASS_TIMEOUT_SECONDS` | | `25` | Overpass query time limit (5–120) |
| `GOOGLE_PLACES_API_KEY` | if `google` | | **Server** key for Places API (New). Restrict it to your server IPs and to Places API (New). Never the Android key. A placeholder value is detected: search reports "misconfigured" and Google is never called. |
| `PLACES_INCLUDED_TYPES` | | `park,hiking_area,national_park,campground` | Place types for "nearby" |
| `PLACES_RATE_LIMIT_PER_MINUTE` | | `30` | Per-user limit on `/places/*` (protects the shared or paid quota) |

The server **refuses to start** if configuration is missing or invalid and prints every problem at once. Examples: no signing key, a non-Ed25519 key, `JWT_ISSUER`/`JWT_AUDIENCE` missing in production, an access-token TTL over 1 h.

---

## Database: migrations and seed

- **Migrations** live in `src/db/migrations/` and are registered in `src/db/migrator.ts`. They are applied in order by `npm run db:migrate` (in production: `node dist/src/db/migrate-cli.js`). History is kept in the `kysely_migration` table.
- They are **forward-only**: there are no down migrations. To change the schema, add a new migration with the next number. Never edit one that has been applied anywhere. To undo a production migration, restore the backup taken right before it. **Back up before every production migration.**
- The schema is reproducible from an empty database. The test suite checks this on every run.
- **Seed** (`npm run db:seed`, needs `SEED_ALLOW=true`, refused in production): upserts the 17 demo quests (each with its own provider-neutral `imageKey`, see `QUEST_IMAGE_KEYS`) and 9 badges by slug, so IDs stay stable and re-running is safe. It also upserts 4 community-challenge **definitions** (dates are set relative to the first seed run and never moved on re-runs). It creates **no users, no passwords, no memberships and no participation counts**. Place names, distances and availability text are demo data, marked "(demo)" where they look like real places.

Schema summary (all timestamps `timestamptz` in UTC):

| Table | Purpose and key constraints |
|---|---|
| `users` | Lower-cased unique `email`, argon2id `password_hash` (never returned), names, IANA `timezone`, `status` |
| `refresh_tokens` | SHA-256 `token_hash` (unique), `family_id` for rotation and reuse detection, `expires_at`, `revoked_at` |
| `quests`, `quest_steps` | Catalog. Unique `slug`. Enums for category and difficulty. XP 1–10,000. Ordered steps. |
| `user_quests` | Assignments. Status `active`/`completed`/`expired`, with a CHECK tying each status to its timestamps. **Partial unique index: one active assignment per user per quest.** |
| `achievements`, `user_achievements` | Badge catalog with machine-readable criteria. `(user, achievement)` primary key. |
| `activity_events` | Append-only ledger. **Total XP = SUM(`xp_delta`)**. A unique index allows one `quest_completed` event per assignment. |
| `notifications` | Per-user, `read_at` null = unread |
| `outdoor_sessions` (migration 0002) | Self-reported sessions: `status` active/finished/abandoned, `started_at`, `ended_at`, `credited_seconds` (0–28,800), frozen `start_local_date`. CHECKs tie status to fields. **Partial unique index: one active session per user.** |
| `challenges` (0002) | Definitions: unique `slug`, `metric` enum, `metric_param`, `target`, `starts_at` < `ends_at`, `is_active` |
| `challenge_memberships` (0002) | `(challenge, user)` primary key, `joined_at`, `left_at` (null = member) |
| | 0002 also adds `users.weekly_outdoor_goal_minutes` (default 120), the activity types `outdoor_session_finished` and `challenge_joined`, and `activity_events.challenge_id`. |

Derived values (XP, level, streak, quest count, offline hours, weekly outdoor minutes, challenge progress and participant counts) are **computed from these rows on read**, never stored as counters.

---

## Tests and quality gates

```bash
npm run check        # = typecheck + lint + all tests
npm test             # vitest; starts a throwaway PostgreSQL automatically
npm run typecheck
npm run lint
npm run openapi      # regenerate openapi.json after changing any route schema
npm run build && npm start
```

- Every test file runs against its **own freshly migrated database** on a real PostgreSQL: embedded via npm, or `TEST_DATABASE_URL`. No shared mutable data, no network, no credentials.
- Time is injected (`clock`), so deadlines, streak boundaries, DST and token expiry are tested deterministically.
- **Coverage:**
  - config validation;
  - migrations from empty, and constraints;
  - idempotent seed;
  - register/login/refresh/logout, including refresh-token reuse detection;
  - rate limits and the per-account throttle;
  - log redaction;
  - cross-user isolation;
  - quest filtering, search and pagination;
  - accept/check-in transaction: replay, concurrency, once-per-day XP, level-up, expiry;
  - streaks across days and timezones;
  - achievement rules;
  - notification read state;
  - outdoor sessions: duplicate start/finish, 8 h cap, 12 h abandonment, cross-midnight and timezone week boundaries, other users' sessions;
  - challenges: join/leave/rejoin idempotency, ended and deactivated challenges, counts from real members only, progress window (activity before joining excluded);
  - places: disabled provider (503), fake provider, upstream failure (502), rate limit, `no-store`, coordinates never logged, area search validation.
- `test/overpass.test.ts` covers the OpenStreetMap provider with **mocked** Overpass responses only (no real public requests): query building and name escaping, node/way/relation parsing with centres, User-Agent, cache and TTL, timeouts, overload and backoff, malformed and oversized responses, the daily budget and the one-at-a-time queue.
- `test/contract.test.ts` validates real responses against `openapi.json` and fails if the committed file is stale.

---

## API reference

Base path `/api/v1`. JSON in and out. Request bodies are limited to 16 KB, and unknown body fields are ignored. Times are ISO-8601 UTC. IDs are UUIDs generated by the server.

**Auth:** send `Authorization: Bearer <accessToken>`. User-owned data is always taken from the token's user. The client never sends a user ID.

**Errors**: every non-2xx response uses the same envelope. `requestId` matches the `x-request-id` response header.

```json
{ "error": { "code": "VALIDATION_ERROR", "message": "Some fields are invalid.",
             "details": [{ "field": "email", "message": "must match format \"email\"" }] },
  "requestId": "6f1c…" }
```

| Code | HTTP | When |
|---|---|---|
| `VALIDATION_ERROR` | 400 | Bad or missing fields. `details` lists them. |
| `BAD_REQUEST` | 400 | Unreadable body: malformed JSON, or `Content-Type: application/json` with an empty body |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | A body that isn't JSON. This includes an empty POST/DELETE that an HTTP client labels `application/x-www-form-urlencoded` (Android's `HttpURLConnection` does this for bodyless requests). |
| `UNAUTHORIZED` | 401 | Missing, invalid or expired access token, or invalid refresh token |
| `INVALID_CREDENTIALS` | 401 | Login failed. Same message whether the email exists or not. |
| `FORBIDDEN` | 403 | Wrong password when deleting the account |
| `NOT_FOUND` | 404 | Unknown resource, **including another user's resources** |
| `EMAIL_TAKEN` | 409 | Register with an existing email |
| `QUEST_EXPIRED` | 409 | Check-in after the deadline |
| `QUEST_UNAVAILABLE` | 409 | Accepting a deactivated quest |
| `SESSION_ABANDONED` | 409 | Finishing an outdoor session that ran over 12 h (closed with 0 credit) |
| `CHALLENGE_ENDED` | 409 | Joining (as a newcomer) or leaving a challenge that has ended |
| `CHALLENGE_UNAVAILABLE` | 409 | Joining a deactivated challenge |
| `PAYLOAD_TOO_LARGE` | 413 | Body over 16 KB |
| `RATE_LIMITED` | 429 | Too many auth attempts |
| `PLACES_AREA_REQUIRED` | 400 | OpenStreetMap search without an area or point (it can't search names worldwide) |
| `PLACES_AREA_TOO_LARGE` | 400 | Area search box bigger than 0.25° per side (with `osm`, nearby radii above 10 km are clamped, not rejected) |
| `PLACES_UPSTREAM_ERROR` | 502 | The places provider failed, or sent a malformed or oversized response (Google also: timed out after 8 s) |
| `PLACES_BUSY` | 503 | Overpass is overloaded or in backoff, the server's queue is full, or the daily Overpass budget is used up. Has a `Retry-After` header. |
| `PLACES_TIMEOUT` | 504 | The Overpass query timed out |
| `SERVICE_UNAVAILABLE` | 503 | Readiness check: database unreachable |
| `PLACES_DISABLED` | 503 | No places provider is configured (`PLACES_PROVIDER=none`) |
| `PLACES_MISCONFIGURED` | 503 | A provider is selected but its server key is missing, a placeholder, or rejected by the provider (bad key, API not enabled, billing off, IP restriction) |
| `INTERNAL` | 500 | Unexpected error. Details are only in the server log, under the request ID. |

**Pagination:** list endpoints take `page` (≥ 1, default 1) and `pageSize` (1–50, default 20), and return `{ items, page, pageSize, total }`. `total` is computed by the server for the current filters.

### Health

| | |
|---|---|
| `GET /health` (alias `/health/ready`) | Readiness. `200 {"status":"ok","database":"ok"}`, or `503 SERVICE_UNAVAILABLE` |
| `GET /health/live` | Liveness. `200 {"status":"ok"}`. Never touches the database. |

### Auth

#### `POST /auth/register` (public, rate-limited)
```json
{ "firstName": "Alex", "lastName": "Morgan", "email": "alex@example.com",
  "password": "at-least-8-chars", "timezone": "Asia/Manila" }
```
- `firstName`: 1–50 characters after trimming. `lastName`: optional.
- `password`: 8–128 characters.
- `timezone`: an IANA name. The app sends the device's zone. It is used for "today", deadlines and streaks.
- The email is trimmed and lower-cased by clients, then normalized again by the server.

→ **201**
```json
{ "user": { "id": "…", "email": "alex@example.com", "firstName": "Alex", "lastName": "Morgan",
            "timezone": "Asia/Manila", "avatarUrl": null, "createdAt": "2026-12-04T03:00:00.000Z" },
  "tokens": { "tokenType": "Bearer", "accessToken": "eyJ…", "accessTokenExpiresAt": "…",
              "refreshToken": "q3V…", "refreshTokenExpiresAt": "…" } }
```
Errors: 400 `VALIDATION_ERROR`, 409 `EMAIL_TAKEN`, 429 `RATE_LIMITED`. Registration also creates a welcome notification.

#### `POST /auth/login` (public, rate-limited)
`{ "email": "alex@example.com", "password": "…" }` → **200**, same shape as register.
401 `INVALID_CREDENTIALS` for any failure, with the same message and similar timing for unknown emails. After 10 failures for one email within 15 minutes, further attempts get 429 until the window passes.

#### `POST /auth/refresh` (public, rate-limited)
`{ "refreshToken": "…" }` → **200**, same shape, with a **new** refresh token. The old one is now revoked.
Presenting an already-rotated token is treated as theft: the whole session family is revoked, and the response is 401 `UNAUTHORIZED`. Clients must send one refresh at a time.

#### `POST /auth/logout` (bearer)
`{ "refreshToken": "…" }` → **204**. Revokes this device's session family. Idempotent. Has no effect on other users' tokens.

### Profile

#### `GET /me` (bearer)
→ **200**
```json
{ "id": "…", "email": "…", "firstName": "Alex", "lastName": null, "timezone": "Asia/Manila",
  "avatarUrl": null, "createdAt": "…",
  "stats": { "totalXp": 2680, "level": 3, "levelTitle": "Explorer", "xpIntoLevel": 680, "xpPerLevel": 1000,
             "streakDays": 4, "questsCompleted": 12, "offlineHours": 9 } }
```

#### `PATCH /me` (bearer)
Only `firstName`, `lastName` (string or null) and `timezone` can be changed. Other fields, such as email and id, are ignored. → **200** profile. 400 if nothing valid was sent.

#### `DELETE /me` (bearer, rate-limited)
`{ "password": "…" }` → **204**. Permanently deletes the account and **all** of its rows (assignments, ledger, badges, notifications, sessions). 403 if the password is wrong.

### Quests

#### `GET /quests` (public; bearer optional)
The catalog contains no user data, so it is public. With a valid token, each item's `myStatus` is `"active"` if you hold it. An *invalid* token gets a 401, so clients know to refresh.

| Query | Values | Maps to the Filters screen |
|---|---|---|
| `q` | text ≤ 100 | Search box. Matches title, category or location, case-insensitive. `%`/`_` are literal. |
| `category` | `Outdoors` `Social` `Creative` `Fitness` `Food` `Relax` | Category chips |
| `difficulty` | `Easy` `Medium` `Hard` | Difficulty (omit for "Any") |
| `duration` | `under30` (≤30 min), `under60` (≤60), `60to120`, `halfday` (>120) | Duration |
| `location` | `near` (not at home), `home`, `any` | Location. "Near me" has no geolocation: it means "out of the house". |
| `activity` | `solo`, `group`, `either` | Activity type |
| `featured` | `true` | Home "Recommended": the curated list, by rank |
| `excludeActive` | `true` (signed-in only) | Hides quests you already hold |

→ **200** `{ items: Quest[], page, pageSize, total }`.

Order: featured rank, then title.

`Quest`:
```json
{ "id": "…", "slug": "golden-hour-walk", "title": "Golden Hour Walk", "description": "…",
  "category": "Outdoors", "difficulty": "Easy", "xpReward": 250, "durationMinutes": 30,
  "distanceLabel": "0.8 mi", "locationLabel": "Riverside Park (demo)", "isAtHome": false, "isGroup": false,
  "availabilityLabel": "Best around sunset", "completionWindowHours": null, "tip": "…",
  "imageKey": "hike", "featured": true, "myStatus": null }
```
`imageKey` names a bundled app image. Unknown keys fall back to the default photo. No images are hosted remotely.

#### `GET /quests/{questId}` (public; bearer optional)
→ **200** `{ quest, steps: string[], myAssignment: { id, status: "active", acceptedAt, dueAt } | null }`. 404 if the quest is unknown or inactive.

### My quests

#### `GET /me/quests?status=active|completed|expired` (bearer)
Expires your overdue active quests first, then returns
`{ items: UserQuest[], page, pageSize, total, counts: { active, completed, expired } }`.

Order: active by `dueAt` (soonest first); completed/expired newest first.

`UserQuest`:
```json
{ "id": "…", "status": "active", "acceptedAt": "…", "dueAt": "2026-12-04T15:59:00.000Z",
  "completedAt": null, "expiredAt": null, "xpAwarded": null, "quest": { …Quest… } }
```

#### `POST /me/quests` (bearer)
`{ "questId": "…" }`:
- **201** creates an assignment.
- **200** returns your existing active assignment for that quest (safe to retry).

404 if the quest is unknown, 409 `QUEST_UNAVAILABLE` if it is inactive.

#### `POST /me/quests/{userQuestId}/check-in` (bearer)
Body: `{}` with `Content-Type: application/json` (the `EmptyRequest` schema). Check-in takes no input and stays honor-based; the client never sends XP or location, and any fields it does send are ignored. → **200**
```json
{ "userQuest": { …status "completed"… }, "replayed": false, "xpAwarded": 250, "leveledUp": false,
  "unlockedAchievements": [{ "id": "…", "slug": "first-step", "name": "First Step" }],
  "stats": { …same as /me… } }
```
- **Retry-safe:** calling it again returns the stored outcome with `"replayed": true` and awards nothing.
- 409 `QUEST_EXPIRED` after the deadline. The assignment is moved to expired.
- 404 for unknown IDs **or another user's assignment**.

### Achievements, notifications, activity

| Endpoint | Response |
|---|---|
| `GET /me/achievements` | `{ items: [{ id, slug, name, description, iconKey, unlocked, unlockedAt }], unlockedCount, total }` in display order |
| `GET /me/notifications` | Paginated, newest first, plus `unreadCount`. Item: `{ id, type, title, body, targetType: "quest" \| "user_quest" \| "achievements" \| null, targetId, read, readAt, createdAt }`. Clients format relative times from `createdAt`. |
| `PATCH /me/notifications/read` | Body `{ "ids": [..] }` marks those (only yours); `{}` marks all. → `{ updated, unreadCount }` |
| `GET /me/activity` | Paginated ledger, newest first: `{ id, type, xpDelta, createdAt, quest: {id,title} \| null, achievement: {id,name} \| null, challenge: {id,title} \| null, level, minutes }`. Types: `quest_accepted`, `quest_completed`, `quest_expired`, `achievement_unlocked`, `level_up`, `outdoor_session_finished` (with self-reported `minutes`), `challenge_joined`. |

Notification types: `welcome`, `quest_completed`, `quest_expired`, `achievement_unlocked`, `level_up`. They are generated by the server when those events happen. There are no push notifications and no timed reminders (out of scope; push would need a Firebase project).

### Progress and outdoor sessions (self-reported)

Outdoor time comes **only** from sessions the user starts and stops. It is never inferred from quests, check-ins or XP.

| Endpoint | Behaviour |
|---|---|
| `GET /me/progress?period=week[&date=YYYY-MM-DD]` | The ISO week (Mon–Sun, **in the user's timezone**) containing `date` (default: today). Returns `{ period, timezone, start, end, isCurrentWeek, outdoor: { totalMinutes, goalMinutes, goalPercent, sessionsCount, selfReported: true, activeSession }, days[7]: { date, outdoorMinutes, questsCompleted }, achievements: [... , progress: { current, target }], recentActivity[10] }`. Every number is computed from the user's own rows; a new user gets zeros. |
| `POST /me/outdoor-sessions` | Body `{}`. Starts a session → **201**. If one is already running, returns it → **200** (one active session per user, enforced by a partial unique index). |
| `POST /me/outdoor-sessions/{id}/finish` | Body `{}`. Stops it and credits `min(elapsed, 8 h)` → `{ id, status: "finished", startedAt, endedAt, creditedMinutes, localDate, capped }`. Repeating it returns the same result. Another user's ID → 404. Over 12 h → 409 `SESSION_ABANDONED`. |
| `GET /me/outdoor-sessions` | Paginated history, newest first, plus `active` (the running session or null). |

`PATCH /me` accepts `weeklyOutdoorGoalMinutes` (15–2520, default 120), and `GET /me` returns it.

### Community challenges

Only challenge **definitions** are seeded. Participant counts and progress come from real membership rows and the user's real activity; no users or memberships are seeded.

| Endpoint | Behaviour |
|---|---|
| `GET /challenges?status=active\|upcoming\|ended` | Public (bearer optional; with a token each item includes your `membership` and `progress`). Default `active`. Item: `{ id, slug, title, description, imageKey, metric, metricParam, target, goalLabel, startsAt, endsAt, durationDays, status, participantsCount, membership: { joinedAt } \| null, progress: { current, target, percent, completed } \| null }` |
| `GET /challenges/{id}` | One challenge, same shape. Inactive or unknown → 404. |
| `GET /me/challenges` | `{ items }` you joined and haven't left; running ones first. |
| `POST /challenges/{id}/join` | Body `{}`. **201** on first join or rejoin, **200** if already a member (idempotent). Ended → 409 `CHALLENGE_ENDED` for newcomers (a member's retry still gets 200). Deactivated → 409 `CHALLENGE_UNAVAILABLE`. |
| `DELETE /challenges/{id}/join` | Body `{}`. Leave → **204**; repeating it is harmless. Ended → 409 `CHALLENGE_ENDED` (history is frozen). |

### Nearby places (optional)

| Endpoint | Behaviour |
|---|---|
| `GET /places/status` | `{ enabled, provider, attribution, attributionUrl, requiresArea, reason }`. `reason` is `null`, `"disabled"` or `"misconfigured"`. `requiresArea` is `true` for `osm` (no worldwide name search). It makes no provider call, so the app can say "not set up" before asking for location. |
| `GET /places/nearby?lat&lng[&radius=100..20000, default 3000]` | Outdoor places near a point |
| `GET /places/search?q=(2–100 chars)[&lat&lng]` | Text search, biased to a point. With `osm` a point is **required** (else 400 `PLACES_AREA_REQUIRED`) and the search stays within 10 km of it. |
| `GET /places/area?south&west&north&east[&q]` | Outdoor places inside a box (the app's visible map), optionally filtered by name. South < north, west < east, at most 0.25° per side. No device location needed. |

All need a bearer token, are rate-limited per user, and return `{ provider, attribution, attributionUrl, items: [{ id, name, address, lat, lng, types, mapsUrl }] }` with `cache-control: no-store`. OpenStreetMap results have ids like `osm:way/123`, `mapsUrl` pointing at openstreetmap.org, `attribution: "© OpenStreetMap contributors"` and the ODbL copyright page as `attributionUrl`. With `PLACES_PROVIDER=none` they answer **503 `PLACES_DISABLED`**. With `google` but no usable key (empty, or not a 39-character `AIza…` key), or `osm` without a real `OSM_CONTACT`, they answer **503 `PLACES_MISCONFIGURED`** without calling the provider. See [../docs/MAPS_AND_PLACES.md](../docs/MAPS_AND_PLACES.md) for the provider comparison and key setup.

---

## Business rules

All of these are implemented in `src/domain/` and `src/services/` and covered by tests.

**Levels** (D3):
- `level = 1 + floor(totalXp / 1000)`; `xpIntoLevel = totalXp mod 1000`.
- Titles: level 1–4 Explorer, 5–9 Trailblazer, 10+ Pathfinder.

**XP:**
- XP comes only from `quests.xp_reward` at check-in time, snapshotted into `user_quests.xp_awarded`.
- **XP for the same quest is awarded at most once per local calendar day.** A later same-day completion is recorded with 0 XP and doesn't count toward stats or badges (D4).

**Deadlines:** when you accept a quest, `dueAt` is set to one of:
- acceptance time + the quest's `completionWindowHours`, if it has one;
- otherwise **23:59 in your timezone today**. If you accept in the last minute of the day, it becomes 23:59 tomorrow.

**Expiry:**
- There is no background job. Overdue active assignments are moved to `expired` at the moment you list your quests, accept one, or check in.
- Each expiry writes a ledger event and a notification. Expiry and check-in can't both happen.
- An expired quest can be accepted again.

**Streaks:**
- A day counts if you completed at least one quest on that **calendar date in your timezone**. The date is stored at completion time, so changing your timezone later doesn't rewrite history.
- The streak is the run of consecutive counted days ending **today or yesterday**. Yesterday's streak survives until your local midnight tonight. A fully missed day resets it to 0.
- Only the first completion of a day extends it.

**Offline hours** (D5): the sum of `durationMinutes` of XP-earning completions, floored to whole hours. It is an estimate; the app can't measure real screen-off time.

**Check-in transaction:** check-in is the single place XP, streak inputs, badges and notifications change. Inside one transaction it:
1. Locks the user row, which serializes that user's check-ins.
2. Locks the assignment and validates its state.
3. Completes it and snapshots the XP.
4. Appends the ledger event.
5. Adds a notification.
6. Records a level-up if one happened.
7. Evaluates every locked badge.

It either fully commits or changes nothing. The ledger's unique index is a second guard against double awards.

**Badges:** criteria are data (`criteria_type`, `threshold`, `criteria_param`). Counts use XP-earning completions only. "Early Bird" means a check-in before 07:00 local; "Star Gazer" means 3 check-ins at or after 20:00 local. Both use your current timezone.

**Check-in verification:** honour system. There is no location check or geofence (a known limitation).

**Outdoor sessions:**
- Self-reported, opt-in, start/stop. One active session per user. Starting twice returns the running session; finishing twice returns the same finished session.
- Credit is `min(endedAt − startedAt, 8 h)` (`capped: true` when the cap applied).
- A session left running more than **12 h** is closed as `abandoned` with 0 credit, the next time the user starts or finishes a session, lists sessions or opens progress (no background job).
- A session counts on the **local date it started** (`start_local_date`, frozen at start), so a session crossing midnight belongs to its start day, and changing timezone later doesn't move history.
- Weeks are ISO weeks (Monday–Sunday) in the user's timezone. `goalPercent` is not capped at 100.

**Challenges:**
- Metrics: `quests_completed` (XP-earning completions, optionally of one category), `xp_earned` (from the XP ledger), `outdoor_minutes` (finished sessions).
- Progress counts only activity in the window **[max(joinedAt, startsAt), min(endsAt, now)]**, inclusive. Activity before joining never counts. Leaving and rejoining keeps the original `joinedAt`.
- `participantsCount` is the number of members who haven't left. Ended challenges are read-only: no new joins, no leaving.

**Offline hours (existing Profile stat, D5):** still an estimate from quest durations, as before. It is separate from the new self-reported outdoor time and is not used by Progress or challenges. See "Open question" in the root README.

---

## Security, privacy and retention

**Passwords:** argon2id (19 MiB, t=2, p=1). Passwords are never logged, returned or stored in reversible form.

**Tokens:**
- Access tokens are EdDSA (Ed25519) JWTs with `typ: at+jwt`, `iss`, `aud`, `sub` and a 15-minute expiry. The server also checks that the account still exists and is active on every request.
- Refresh tokens are 256-bit random values. Only their SHA-256 hash is stored. They rotate on every use, and reuse revokes the whole family. Logout revokes the device's family.
- Asymmetric signing means another service could verify tokens using only the public key.
- **Key rotation:** deploy a new `JWT_PRIVATE_KEY`. Existing access tokens then fail within ≤ 15 minutes and clients refresh. Refresh tokens are unaffected because they aren't JWTs.

**Authorization:**
- Every `/me/*` query is filtered by the token's user ID.
- Another user's IDs return 404, so their existence isn't revealed.
- Tested in `lifecycle.test.ts` and `auth.test.ts`.

**Abuse limits:**
- A per-IP limit applies to register, login, refresh and account deletion.
- A per-email login throttle applies after 10 failures in 15 minutes.
- Both are in-memory, so they're only correct for a **single API instance**. Use a shared store such as Redis if you scale out.

**Input handling:**
- JSON-schema validation runs on every route, with a 16 KB body limit.
- Only parameterized SQL is used (Kysely), and `LIKE` wildcards are escaped.
- No CORS headers are sent, since there are no browser clients.

**Logging:** structured pino logs with a request ID. `authorization`, cookies, passwords, tokens and emails are redacted. 500-error details are kept server-side only.

**Data collected:**
- email, first and last name, timezone, password hash;
- quest activity and notifications;
- self-reported outdoor sessions (start/stop times only) and challenge memberships.

**Not collected:**
- **the birthday entered on the Android sign-up screen**, which is checked on the device and never sent (D6);
- location: nearby-search coordinates are forwarded to the provider for that one request and are **never stored or logged** (the request logger drops the query string of `/places/*`);
- device identifiers.

**Retention and deletion:**
- `DELETE /me` hard-deletes the account and all owned rows immediately, including outdoor sessions and challenge memberships.
- Revoked and expired refresh-token rows stay until the account is deleted. A periodic purge (`DELETE FROM refresh_tokens WHERE expires_at < now() - interval '7 days'`) is recommended in production.
- Backups follow your hosting provider's retention.

---

## Production checklist

Nothing is deployed by this repository. To run it in production you need to provide:

- [ ] A managed PostgreSQL (14+; developed against 17) with automated backups. Set `DATABASE_URL` with TLS (`?sslmode=require`).
- [ ] A **new** Ed25519 key in a secret manager: `JWT_PRIVATE_KEY`. Never reuse the dev key. Set `JWT_ISSUER` and `JWT_AUDIENCE`.
- [ ] `NODE_ENV=production`, `LOG_LEVEL=info`, and `TRUST_PROXY=true` only behind your proxy.
- [ ] HTTPS termination (platform load balancer or reverse proxy). Do not expose plain HTTP.
- [ ] Build and run: `npm ci && npm run build`. Then `node dist/src/db/migrate-cli.js` (after a backup), then `node dist/src/server.js`.
- [ ] Health checks: liveness `GET /health/live`, readiness `GET /health/ready`.
- [ ] **Do not** run the seed against production. Load the real quest catalog through a reviewed migration or admin process.
- [ ] Set the Android release `touchgrass.apiBaseUrl` to the HTTPS URL (see the root README).
- [ ] Single instance, or move rate limiting to a shared store before scaling out.
- [ ] Optional nearby search, either:
  - free: `PLACES_PROVIDER=osm` with a real `OSM_CONTACT`. Keep `OVERPASS_MAX_REQUESTS_PER_DAY` within the Overpass policy, or point `OVERPASS_URL` at your own instance; or
  - Google: a **server-restricted** Places API (New) key in your secret manager, `PLACES_PROVIDER=google`, and a billing budget alert.
  - Leave `PLACES_PROVIDER=none` to keep it off.
