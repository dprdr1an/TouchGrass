# Touch Grass: Implementation Assessment (Phase 1)

Status: **phases 1–7 implemented (2026-12-04).** D1, D2, D3 and D5 were confirmed by the owner; D4, D6, D7, D8 and D9 use the proposed defaults. See §10 for what was built and verified.
Date: 2026-12-04. Labels: **[V]** = verified by inspecting files or running a command; **[I]** = inferred, to be confirmed.

---

## 1. What was inspected and how

- The checkout at `~/Downloads/TouchGrass-main`: every file, all 144 of them (37 outside `res/`, 107 under `app/src/main/res`). I read the Gradle files, version catalog, manifest, all 26 Java sources, the layouts and the values resources. [V]
- I compared each file's MD5 checksum against the project as originally generated in this chat. They match byte-for-byte, except `app/build.gradle.kts` and `gradle/libs.versions.toml` (see §2.6). [V]
- I searched for TODO/FIXME, network code (`http`, `URL`, `Socket`), databases (`SQLite`, `Room`), secrets (`password`, `secret`, `key`) and tests. I found no network code, no database code, no secrets and no test sources. The only `http` strings are XML namespace URIs. [V]
- **Git:** the folder has no `.git` directory, so `git status` cannot run. The `-main` suffix suggests a GitHub "Download ZIP" of a `main` branch [I]. The live repository may differ, so any later work must be merged into the real clone, not just this archive.

## 2. Verified existing architecture and features

### 2.1 Build and toolchain [V]
| Item | Value |
|---|---|
| Modules | single `:app`, namespace/applicationId `com.touchgrass.app` |
| Language/UI | Java (source/target 11), XML layouts, no Kotlin sources |
| Gradle | Kotlin DSL, version catalog, wrapper 8.14.3, AGP 8.10.1 |
| SDK | compileSdk 35, targetSdk 35, minSdk 26 |
| Dependencies | `appcompat 1.7.0`, `recyclerview 1.3.2`, `junit 4.13.2` (test, but no tests exist), plus `platform("org.jetbrains.kotlin:kotlin-bom:1.8.22")` |
| Manifest | 7 activities, launcher `WelcomeActivity`, **no `INTERNET` permission**, all portrait |
| Theme | AppCompat; `values-v35` opts out of edge-to-edge enforcement |

### 2.2 Code structure [V]
```
model/   Quest, Achievement, AppNotification, HistoryEntry       (plain Java objects)
data/    DataRepository (singleton), FilterState
ui/      WelcomeActivity, AuthActivity, MainActivity (+ Home/Explore/MyQuests/Profile fragments),
         QuestDetailActivity, FiltersActivity, NotificationsActivity, AchievementsActivity
adapter/ QuestCardAdapter, MyQuestsAdapter, NotificationAdapter, AchievementAdapter
util/    Ui (helpers, check-in dialog, bell binding), FlowLayout
```
Every screen and adapter reads and mutates `DataRepository.get()` directly on the main thread. There is no interface between the UI and the data layer.

### 2.3 Screens and navigation [V]
All match the README navigation map: Welcome → Sign Up/Log In (segmented) → `MainActivity` (bottom nav: Home, Explore, My Quests, Profile). From those: Quest Detail, Filters (draft/apply/cancel), Notifications, Achievements. Back from a non-Home tab returns to Home. Logout clears the task and returns to Welcome.

### 2.4 Behaviour implemented in memory [V]
- **Auth:** client-side validation only (required name and birthday, email pattern, password ≥ 8 characters, confirm matches). `signUp()` and `logIn()` just overwrite the in-memory name and email. Any email and password "logs in".
- **Quests:** 17 seeded quests. Fields: id slug, title, category, difficulty, xp, durationMinutes, distance text, location text, atHome, withFriends, deadline *text*, description, steps, tip, a local drawable (every quest uses `photo_hike`).
- **Search/filter:** `search(FilterState, query)` matches title, category or location (case-insensitive). Filters are category (optional), difficulty, duration bucket (optional), location (Near me / Anywhere / At home) and activity type. Explore shows the real result count.
- **Accept:** appends the quest to an ordered active list (no duplicates).
- **Check-in:** removes the quest from active, prepends a completion labelled `"Today"`, adds the quest's XP, increments the quests-done count and returns whether the level rose.
- **Level:** `level = 5 + totalXp / 1000`; progress = `totalXp % 1000`. Titles: <5 Explorer, <10 Trailblazer, otherwise Pathfinder.
- **Notifications:** 4 hard-coded items with literal relative times ("12 min ago"). Read/unread and mark-all-read are supported.
- **Achievements:** 9 entries with a hard-coded `unlocked` boolean. Their criteria are descriptive text only.

### 2.5 Demo-only or process-local [V]
Everything lives in a single `DataRepository` singleton and is lost when the process dies. In particular:
- **Profile:** "Alex Morgan", "Member since March 2025", 2,680 XP, a 12-day streak, 46 offline hours and 38 quests are all constants. Streak and offline hours never change. Quests-done only increments.
- **History:** completion and expiry labels are display strings ("Mon, May 18"), not timestamps. Expiry never happens automatically.
- **Recommendations:** five fixed quest IDs.
- **Deadlines:** strings like "Today, 7:48 PM". Distances are fixed strings ("0.8 mi") with no location data behind them.
- **"Near me":** only excludes `atHome` quests. There is no geolocation.

### 2.6 Discrepancies with the brief's "project facts"
| Brief says | Checkout shows |
|---|---|
| Dependencies are AppCompat, RecyclerView, JUnit | True, plus a **Kotlin BOM platform constraint**. It was added to fix a duplicate-class error between `kotlin-stdlib 1.8.22` and `kotlin-stdlib-jdk7/jdk8 1.6.21`. It is declared inline in `app/build.gradle.kts`, not in the catalog. Keep it. [V] |
| Assess "Git status" | No Git metadata in this checkout. [V] |
| Level formula is `BASE_LEVEL + totalXp / XP_PER_LEVEL` | Confirmed (5 and 1000). It was **reverse-engineered** to reproduce the Figma sample ("Level 7, 680 / 1,000 XP, 2,680 XP" in the design). It was not a product rule: under it, a brand-new user starts at Level 5. → Open decision D3. [V, from authorship of the prototype] |
| Everything else in the facts list | Confirmed. [V] |

## 3. Missing behaviours (gap list)

1. Real accounts: password hashing, unique email, sessions, token refresh, logout revocation, session restore on launch.
2. Durable server-side state for quest assignments, completions, XP, streaks, achievements, notifications and activity.
3. Authorization: per-user scoping of every user-owned resource.
4. Real timestamps and timezone-aware "today", streak and deadline logic.
5. Server-authoritative XP, level, streak and achievement unlocking, with check-in made atomic and replay-safe.
6. Quest expiry. Nothing currently moves a quest to `expired`.
7. Event-driven notifications instead of fixtures.
8. Loading, empty, error, offline and retry UI states. Currently every call is synchronous and in memory.
9. Network permission, network security config, a configurable base URL.
10. Tests of any kind, on either side.
11. Account deletion and a data-retention statement.

**Things the UI implies that the data cannot support, so they need a product decision (§8):** the "Offline" hours stat (no data source exists), "check in within the quest zone" (no geofencing), "best between 6:45–7:45 PM" and sunset deadlines (no astronomy or location data), and the birthday collected on sign-up but never used.

## 4. Build and verification constraints [V]

| Environment | Can do | Cannot do |
|---|---|---|
| **Cloud workspace** (where I work) | JDK 21, Node 22, npm, PyPI, raw GitHub. **A real PostgreSQL 19.0 server ran here** via the `embedded-postgres` npm binaries, and argon2id hashing ran via `@node-rs/argon2`. Java sources compile against `android.jar` plus hand-written AndroidX stand-ins (done before for this app). | Google Maven, Maven Central and `services.gradle.org` are refused by network policy (HTTP 403 at the proxy). So **no Android Gradle build, no lint, no emulator or instrumented tests, and no Maven/Gradle-based backend builds.** The JUnit and org.json jars cannot be downloaded (the `android.jar` org.json is stubs). Their sources are reachable on raw GitHub, so JVM unit tests could be compiled from source [I]. |
| **Device shell** (Linux aarch64 VM on your Mac, not macOS itself) | Node 22, npm, Java. Reads and writes the connected folder. | Same Maven/Google/Gradle blocks. No Docker, no `psql`. **No access to Android Studio or the Android SDK on the Mac.** |
| **Your Mac / Android Studio** | Full Gradle build, lint, emulator, instrumented tests. Probably Docker [I, unknown]. | n/a |

**Consequence:** whatever I write for Android can only be compile-checked here, against `android.jar` and stand-ins. The authoritative Android build, lint and UI test run must happen in Android Studio. I will list these as "pending owner run" and will not report them as passed.

## 5. Chosen architecture (D1 and D2 confirmed)

### 5.1 Backend: Node.js 22 LTS + TypeScript, Fastify, PostgreSQL (recommended)
| Concern | Choice | Why |
|---|---|---|
| HTTP | Fastify 5 | Small, fast, built-in JSON-schema validation, structured logging (pino) with `redact`, and a mature plugin set for rate limiting and swagger. |
| Schemas and contract | TypeBox schemas → Fastify validation **and** OpenAPI 3.1 via `@fastify/swagger` | One source of truth for validation, docs and contract tests. |
| DB access | `pg` + **Kysely** (typed SQL builder, parameterized only) | No ORM magic, explicit transactions and `SELECT … FOR UPDATE`, no engine binary download (Prisma's engine host is likely blocked here [I]). |
| Migrations | Kysely `Migrator`, forward-only, ordered TS files, history table | Native to the stack. Reproducible from an empty database. |
| Passwords | argon2id (`@node-rs/argon2`; OWASP params m=19 MiB, t=2, p=1) | Verified running here. |
| Tokens | `jose`: **EdDSA (Ed25519)** access JWTs (15 min) + opaque rotating refresh tokens (30 days, stored as SHA-256 hashes, reuse detection revokes the token family) | Asymmetric signing means the verify key can be shared without the signing key. Refresh tokens stay revocable server-side. |
| Rate limits | `@fastify/rate-limit` (in-memory: single instance only, documented) | Register, login and refresh: e.g. 10/min per IP plus per-email for login. |
| Tests | Vitest + Fastify `inject` + **a real PostgreSQL** (embedded locally, or `TEST_DATABASE_URL`), one fresh database per test file | Isolated, no shared mutable data. Verified feasible here. |
| Local dev DB | `npm run db:dev` (embedded Postgres, no Docker) **and** an optional `docker-compose.yml` with `postgres:16` | Works whether or not Docker is installed. |

**Alternative considered: Spring Boot 3 (Java 21) + PostgreSQL + Flyway.**
- *For it:* the strongest repository signal. The app and team are Java/Gradle, so it is easier for the team to explain in an MCO defence.
- *Against it, decisive here:* Maven Central and the Gradle distribution host are blocked in **both** environments I can use. I could not compile or run a single backend test, so every backend phase would be delivered unverified.

Node/TypeScript lets each phase actually be built and tested before hand-off. **→ Decision D1.** Firebase and Supabase were rejected: they are hosted services that need credentials and would silently pick a vendor, which the brief rules out.

### 5.2 Android (keep Java/XML and every current screen)
- **Layers:** `api/` (HTTP client, DTOs, JSON mappers, `ApiException` carrying the error code) → `data/` (repository **interfaces** + remote implementations) → `session/` (SessionManager, TokenStore) → existing `model/` → UI with an explicit `UiState<T>` (loading / content / empty / error(retryable)).
- **HTTP (D2):** recommended **platform `HttpsURLConnection` + `org.json` + one background `ExecutorService`**, behind an `ApiClient` interface.
  - *Pros:* zero new runtime dependencies, no annotation processing, fully compile-checkable here, no further Kotlin-stdlib conflicts (OkHttp 4+ pulls `kotlin-stdlib`).
  - *Cons:* more mapping boilerplate, which unit tests will cover.
  - *Alternative:* Retrofit 2 + OkHttp 4 + Gson. More idiomatic, but cannot be compile-checked here.
- **Token storage:**
  - The **access token lives in memory only**.
  - The **refresh token is encrypted with an AES-256-GCM key held in the Android Keystore** (non-exportable) and stored as ciphertext in `SharedPreferences`.
  - Passwords are never stored.
  - Jetpack `security-crypto`'s `EncryptedSharedPreferences` is **avoided** because Google has deprecated it [I, from release notes; verify].
- **Refresh races:** a single synchronized refresher. Concurrent 401s wait for one refresh call. An unrecoverable 401 clears the session and routes to Welcome.
- **Threading and lifecycle:** network calls run off the main thread. Results are posted via the main-looper `Handler`. Fragments and activities cancel their pending callbacks in `onDestroyView`/`onDestroy`, so no leaked views.
- **Local cache: none in v1.** The server is the source of truth. Startup shows a loading state, then content or a retryable error. Check-ins are **never queued offline**. Room is deferred until there is a concrete offline need with conflict rules.
- **Base URL:** `BuildConfig.API_BASE_URL`.
  - Debug default is `http://10.0.2.2:8080/` (the emulator's alias for the host machine), overridable via an untracked `local.properties` key `touchgrass.apiBaseUrl`.
  - For a physical device: use `adb reverse tcp:8080 tcp:8080`, then `http://localhost:8080/`. This avoids opening cleartext to a LAN IP.
  - Release builds **fail the build** unless the URL is `https://`. Needs `buildFeatures { buildConfig = true }`.
- **Network security:** a debug-only `src/debug/res/xml/network_security_config.xml` permits cleartext for `10.0.2.2` and `localhost` only. Release keeps the platform default (no cleartext). Certificate validation is never disabled.
- **Images:** quests carry an `imageKey`. The client maps known keys to bundled drawables (`hike` → `photo_hike`) with that photo as the fallback. No remote image hosting is claimed.
- **Demo data:** removed from production code paths. The seed content moves to the backend's dev seed. There is no silent fallback to mock data after an error.

## 6. Data model (PostgreSQL; UTC `timestamptz` everywhere)

| Table | Key columns and constraints |
|---|---|
| `users` | `id uuid pk`; `email text not null` stored lower-cased + `unique`; `password_hash text not null` (never returned); `first_name text not null`; `last_name text null`; `timezone text not null` (IANA, validated; sent by the device at registration, editable); `avatar_url text null`; `status` enum `active/disabled`; `created_at`, `updated_at` |
| `refresh_tokens` | `id uuid pk`; `user_id fk → users on delete cascade`; `family_id uuid`; `token_hash text unique`; `expires_at`; `revoked_at null`; `replaced_by uuid null`; `created_at`; index `(user_id)` |
| `quests` | `id uuid pk`; `slug text unique`; `title`; `description`; `category` enum (Outdoors, Social, Creative, Fitness, Food, Relax); `difficulty` enum (Easy, Medium, Hard); `xp_reward int check > 0`; `duration_minutes int check > 0`; `distance_label`, `location_label` (presentation text, labelled demo in the seed); `is_at_home bool`; `is_group bool`; `availability_label text null` (display only); `completion_window_hours int null`; `tip`; `image_key`; `is_active bool`; `featured_rank int null`; `created_at`, `updated_at`; indexes on `(is_active, category)`, `(difficulty)`, `(duration_minutes)` |
| `quest_steps` | `quest_id fk on delete cascade`; `position int`; `body text`; `pk (quest_id, position)` |
| `user_quests` | `id uuid pk`; `user_id fk`; `quest_id fk`; `status` enum `active/completed/expired`; `accepted_at`; `due_at`; `completed_at null`; `expired_at null`; `xp_awarded int null` (snapshot at completion); `completion_local_date date null`; check constraints tie each status to its timestamps; **partial unique index `(user_id, quest_id) where status = 'active'`**; index `(user_id, status, accepted_at desc)` |
| `achievements` | `id uuid pk`; `slug unique`; `name`; `description`; `icon_key`; `criteria_type` enum (`quests_completed`, `streak_days`, `category_completed`, `group_quests_completed`, `early_check_in`, `level_reached`); `threshold int`; `criteria_param text null` (e.g. a category); `sort_order` |
| `user_achievements` | `user_id fk`; `achievement_id fk`; `unlocked_at`; **`pk (user_id, achievement_id)`** |
| `activity_events` | `id uuid pk`; `user_id fk`; `type` enum (`quest_accepted`, `quest_completed`, `quest_expired`, `achievement_unlocked`, `level_up`); `user_quest_id null fk`; `quest_id null fk`; `achievement_id null fk`; `xp_delta int not null default 0`; `created_at`; index `(user_id, created_at desc)` |
| `notifications` | `id uuid pk`; `user_id fk`; `type`; `title`; `body`; `target_type null` (`quest`, `user_quest`, `achievements`); `target_id null`; `read_at null`; `created_at`; index `(user_id, created_at desc)` + partial index on unread |

**Derived values, not stored:**
- **Total XP** = `SUM(activity_events.xp_delta)` for the user. The ledger is the single source of truth, with no redundant counter. If performance ever needs a cached `users.total_xp`, it would be updated in the same transaction and checked by a reconciliation test.
- **Level, title, progress** are computed by one backend module (D3).
- **Streak** is computed from `user_quests.completion_local_date` (rules below).
- **Quests completed** = count of completed `user_quests`.

**Business rules (proposed defaults; change any of them):**
- **Acceptance:** at most one *active* assignment per user per quest, enforced by the DB index. A repeated accept returns the existing active assignment (`200`, idempotent). Re-accepting after completion or expiry creates a new assignment.
- **Due time:** `due_at` = accepted_at + `completion_window_hours` if the quest sets one; otherwise the **end of the user's local day** on the day of acceptance.
- **Expiry:** applied lazily and authoritatively. Every read of the user's quests, and every check-in, first runs `UPDATE … SET status='expired' WHERE status='active' AND due_at < now()` for that user, writing `quest_expired` events and notifications in the same transaction. There is no background scheduler in v1.
- **Check-in, in one transaction:**
  1. Lock the assignment row (`FOR UPDATE`).
  2. If it is already completed, return the **original result** (`200`, `replayed: true`) and award nothing.
  3. If it is expired, return `409 QUEST_EXPIRED`.
  4. Otherwise: set it completed, snapshot `xp_awarded` from the quest's current `xp_reward` (the client never sends XP), and set `completion_local_date` in the user's timezone.
  5. Insert the `quest_completed` event (+XP), evaluate achievements (insert `user_achievements` + `achievement_unlocked` events + notifications), and add a `level_up` event and notification if the level rose.
  6. Commit, then return the updated summary.
- **Repeat farming:** a quest can be re-done, but **XP for the same quest is awarded at most once per local day** (a later same-day completion is recorded with 0 XP). → D4.
- **Streak:** "days" are calendar dates in the user's timezone *at the time of completion* (stored, so changing timezone later doesn't rewrite history).
  - The current streak counts consecutive dates with ≥ 1 completion, ending **today or yesterday**. A streak survives until the end of today if yesterday counts.
  - A fully missed day resets it to 0.
  - Only the first completion of a day extends it.
- **Check-in verification:** honour system in v1. There is no location permission and no geofence. This is documented as a known limitation.
- **Notifications:** generated by backend events only (quest completed, achievement unlocked, level up, quest expired). There is no push (FCM needs a Firebase project and credentials) and no timed reminders in v1. The client formats relative times from `createdAt`.

## 7. API outline (`/api/v1`, JSON)

Full request/response examples, validation and error cases go in `backend/README.md` + `backend/openapi.json`, generated from the same schemas, before any Android wiring.

| Method and path | Auth | Notes |
|---|---|---|
| `POST /auth/register` | public, rate-limited | `{firstName, lastName?, email, password, timezone}` → `201 {user, accessToken, accessTokenExpiresAt, refreshToken}`. Duplicate email → `409 EMAIL_TAKEN`. |
| `POST /auth/login` | public, rate-limited | Generic `401 INVALID_CREDENTIALS`. A constant-time path is used even for unknown emails. |
| `POST /auth/refresh` | refresh token | Rotates the token. A reused, revoked token revokes the whole family and returns `401`. |
| `POST /auth/logout` | bearer + refresh token in body | Revokes that refresh token. `204`, idempotent. |
| `GET /me` | bearer | Profile + `{totalXp, level, levelTitle, xpIntoLevel, xpPerLevel, streakDays, questsCompleted, memberSince}`. |
| `PATCH /me` | bearer | Allowed fields only: `firstName`, `lastName`, `timezone`. |
| `DELETE /me` | bearer + password confirm | Hard-deletes the account and all owned rows (cascade). |
| `GET /quests` | **optional** bearer | `q`, `category`, `difficulty`, `maxDuration`/duration bucket, `location` (`near`/`any`/`home`), `activity` (`solo`/`group`/`either`), `featured`, `page`, `pageSize` (≤ 50) → `{items, page, pageSize, total}`. The catalog contains no user data, so it is public. With a valid token, each item also carries a `myStatus` flag. |
| `GET /quests/{id}` | optional bearer | Quest + steps + `myAssignment` (when authenticated). Unknown or inactive → `404`. |
| `GET /me/quests?status=active\|completed\|expired` | bearer | Runs lazy expiry first. Paginated, newest first. |
| `POST /me/quests` | bearer | `{questId}` → `201` new / `200` existing active assignment. |
| `POST /me/quests/{userQuestId}/check-in` | bearer | Transactional (see §6). Another user's assignment → `404`, not `403`, so IDs aren't revealed. |
| `GET /me/achievements` | bearer | Catalog + `unlockedAt` per item + counts. |
| `GET /me/notifications` | bearer | Paginated + `unreadCount`. |
| `PATCH /me/notifications/read` | bearer | `{ids?: [...]}`. Omitting `ids` marks all read. |
| `GET /me/activity` | bearer | Paginated ledger, used for Profile "Recent win". |
| `GET /health/live`, `GET /health/ready` | public | `ready` checks the DB connection. |

**Error envelope:** `{ "error": { "code", "message", "details"? }, "requestId" }`. Internal errors return a generic message; details are logged server-side with the request ID. Validation errors list fields. Codes: `VALIDATION_ERROR`, `UNAUTHORIZED`, `INVALID_CREDENTIALS`, `FORBIDDEN`, `NOT_FOUND`, `EMAIL_TAKEN`, `QUEST_EXPIRED`, `RATE_LIMITED`, `INTERNAL`.

**Security:**
- Body limit 16 KB.
- Email is normalized (trim + lower-case).
- Name length ≤ 50. Password 8–128 characters.
- Logs redact `authorization`, `password`, `refreshToken`, `accessToken` and email.
- Production startup **fails** if `DATABASE_URL`, `JWT_PRIVATE_KEY`, `JWT_ISSUER` or `JWT_AUDIENCE` is missing.
- No CORS (there are no browser clients).
- TLS is terminated by the hosting platform in production.

**Environment variables (`.env.example`, placeholders only):**
`NODE_ENV`, `PORT`, `DATABASE_URL`, `TEST_DATABASE_URL`, `JWT_PRIVATE_KEY` (PEM, Ed25519), `JWT_ISSUER`, `JWT_AUDIENCE`, `ACCESS_TOKEN_TTL` (default 15m), `REFRESH_TOKEN_TTL` (default 30d), `LOG_LEVEL`, `SEED_ALLOW` (seed refuses to run unless it is set and `NODE_ENV != production`). A `npm run keys:dev` script generates a local key pair into the ignored `.env`.

**Seed:** idempotent upserts keyed on slug, covering the 17 quests and 9 achievements adapted from `DataRepository`. Location, distance and schedule text are labelled as demo data in the seed. **No seeded user and no default password.**

**Prototype state:** the in-memory sample profile and progress are discarded, not migrated. There is no persisted source to import from.

## 8. Risks and open decisions

| # | Decision / risk | Proposed default |
|---|---|---|
| **D1** | Backend stack | **Decided:** Node/TS + Fastify + PostgreSQL |
| **D2** | Android HTTP | **Decided:** platform `HttpsURLConnection` + `org.json` |
| **D3** | Level rule | **Decided:** `level = 1 + floor(totalXp / 1000)`; titles <5 Explorer, <10 Trailblazer, else Pathfinder |
| **D4** | Repeat completions of the same quest | Allowed; XP at most once per quest per local day |
| D5 | "Offline" hours stat | **Decided:** sum of estimated durations of XP-earning completed quests, floor to hours; label kept |
| D6 | Birthday on sign-up is collected but unused (privacy: data minimization) | Keep the field for a client-side 13+ age check; **don't send or store it** |
| D7 | Honour-system check-in (no geofence) allows XP farming | Accept for v1; documented |
| D8 | No push / timed reminders | In-app, event-driven notifications only |
| D9 | Recommendations | `featured_rank` from the seed, excluding the user's active quests |
| R1 | Android build/lint/tests can't run in my environments | Every Android change gets compile-checked against `android.jar`; owner runs `./gradlew assembleDebug lint testDebugUnitTest` in Android Studio after each Android phase |
| R2 | In-memory rate limiting isn't shared across instances | Single instance documented; Redis is out of scope |
| R3 | The live repo may differ from this ZIP | Work is delivered as a self-contained folder plus a file list, to merge into the real clone |
| R4 | `JWT_PRIVATE_KEY` handling | Env/secret manager only; `.env` git-ignored; never in Gradle or resources |
| R5 | Scope/time: this is a large build for a class prototype | Single service, no microservices/K8s/cloud; phases 2–7 as in the brief, each ending in a runnable, tested state |

## 9. Phase plan and how each phase is verified

| Phase | Deliverable | Verified by (here) | Owner runs |
|---|---|---|---|
| 2 Backend foundation | Fastify skeleton, config validation, Kysely, migrations, seed, health, OpenAPI, tests | `npm run typecheck lint test` against real PostgreSQL; migrate from empty; seed twice (idempotent) | optional `npm test` |
| 3 Identity & profile | auth/me endpoints + Android session/API layer, Auth screens wired | backend integration tests incl. cross-user and replay cases; Android compile-check + JVM tests of mappers/session (if JUnit/org.json build from source works) | Android Studio build + login smoke test |
| 4 Quest browse | `/quests` list/detail/filter; Explore, Home, Filters wired | contract tests vs OpenAPI; Android compile-check | build + browse/filter smoke test |
| 5 Lifecycle & progression | accept/check-in/expiry transaction, XP/level/streak; My Quests + Detail wired | concurrency test (parallel check-ins award once), streak date-boundary unit tests | build + accept/check-in smoke test |
| 6 Achievements & notifications | unlock engine, notifications, read state; screens wired | unit and integration tests | build + smoke test |
| 7 Reliability & handoff | loading/offline/error states, security review, docs, smoke checklist | full backend suite; final Android compile-check | full manual smoke test (register → restart → restore → browse → accept → check in → verify XP/history/badge/notification → logout) |

## 10. Implementation status and verification (2026-12-04)

**Order of work (deviation from §9):** the backend was built through phase 6 first. Its API reference and OpenAPI were written next, and only then was Android wired, screen by screen. This follows the brief's "document the API before wiring the client". Every Android screen moved off the in-memory singleton in one pass, so there is no half-mock state.

| Phase | Delivered | Verified here | Result |
|---|---|---|---|
| 2 Foundation | Fastify + TS, config validation (fail-fast), Kysely, forward-only migration, idempotent seed (no users), health/readiness, error envelope, request IDs, log redaction, OpenAPI | `npm run check` on a real PostgreSQL 17 (embedded); CLI: migrate ×2, seed ×2, seed guard, keygen, build, server start + `/health`, fail-fast on missing key | ✅ |
| 3 Identity | register/login/refresh (rotation + reuse detection)/logout, `GET/PATCH/DELETE /me`, argon2id, EdDSA JWT, per-IP rate limit + per-email throttle. Android: `ApiClient`, `SessionManager` (single-flight refresh), Keystore `TokenStore`, Auth screens with inline server errors, session restore | backend integration tests; Android JVM tests incl. 8 concurrent 401s → 1 refresh | ✅ |
| 4 Browse | `/quests` search/filters/pagination/featured/excludeActive, detail. Explore (debounced search), Filters (server count for the draft), Home recommendations | tests against the seeded catalog incl. the prototype's default filter set | ✅ |
| 5 Lifecycle | accept (idempotent), lazy expiry, transactional check-in (replay-safe; XP once per quest per local day), levels (D3), streaks, offline hours (D5). My Quests and Quest Detail wired | concurrency test (6 parallel check-ins → 1 award), DST/date-line/streak boundary tests | ✅ |
| 6 Badges & notifications | data-driven badge rules unlocked inside the check-in transaction, event notifications, read state, activity ledger. Profile, Notifications, Achievements wired | rule unit tests, cross-user isolation tests | ✅ |
| 7 Reliability | loading/empty/error + Retry on every data screen, duplicate-tap guards, task cancellation, debug-only cleartext config, HTTPS-only release check, docs, smoke checklist | contract tests (responses ⟷ `openapi.json`), Android fixtures ⟷ live API shape check | ✅ |

**Test results from the final run:**
- Backend `npm run check`: typecheck ✅, ESLint ✅, **112/112 tests** ✅ (11 files).
- Android main sources: **compiled with `javac -Xlint:all` against `android.jar` (API 35)**, using hand-written stand-ins for the AndroidX classes the code calls. 0 errors, 0 warnings.
- Android JVM unit tests: **34/34 passed**. They ran with JUnit 4.13.2, Hamcrest 2.2 and org.json built from source, because Maven is unreachable here. The org.json build is the same version Gradle will use.
- Android instrumented UI tests (7, Espresso + fake repositories): **compile-checked against stand-ins only. Not run.**
- **Not run here, owner must run:** `./gradlew assembleDebug lintDebug testDebugUnitTest connectedDebugAndroidTest`. The Android Gradle build, resource linking (aapt2) and lint have not been executed anywhere yet. Resource references and view IDs were cross-checked by script.

**Still needed from the owner before production:**
- hosting for the API and a managed PostgreSQL;
- an Ed25519 signing key in a secret manager;
- an HTTPS API domain, set as `touchgrass.releaseApiBaseUrl`;
- a reviewed real quest catalog (the seed is demo data).

Nothing has been deployed or published.


## 11. Progress, Community Challenges and Maps (2026-12-04)

**What existed:**
- Home, Explore, My Quests, Profile, Achievements and Notifications on the API.
- An activity ledger and badge rules.
- The Profile "Offline hours" estimate (D5, from quest durations).
- No outdoor-time tracking, challenges, maps or location permission.

**What was added (within the existing architecture):**
- **Backend:**
  - Migration `0002_progress_challenges`: `outdoor_sessions`, `challenges`, `challenge_memberships`, `users.weekly_outdoor_goal_minutes`, two activity types, and `activity_events.challenge_id`.
  - Services `OutdoorService`, `WeeklyProgressService` and `ChallengeService`.
  - A `PlacesProvider` interface: Google Places API (New), disabled (503) and a test fake.
  - Routes under `/me/progress`, `/me/outdoor-sessions`, `/challenges`, `/me/challenges` and `/places`.
  - OpenAPI regenerated and fixtures exported.
  - The quest lifecycle service was renamed `QuestLifecycleService`; its behaviour is unchanged.
- **Android:**
  - Models, `JsonMapper` parsers and the `ProgressRepository`, `ChallengeRepository` and `PlacesRepository` interfaces with remote implementations.
  - `LocationSource` (platform `LocationManager`, one fix) and `PermissionFlow`.
  - `PlaceMapRenderer` (`GoogleMapRenderer` only when `MAPS_API_KEY` is set).
  - Screens `ProgressActivity`, `ChallengesActivity`, `ChallengeDetailActivity` and `NearbyPlacesActivity`.
  - Entry points on Home, Profile and Explore.
  - `ACCESS_COARSE_LOCATION`, the `play-services-maps` 19.2.0 dependency, and the Maps key via `manifestPlaceholders` plus `BuildConfig.MAPS_ENABLED`.

**Rules kept from the brief:**
- Outdoor time is self-reported only.
- No made-up progress: a new user sees zeros.
- Only challenge definitions are seeded.
- Location is requested only on tap, never stored and never logged.
- No background location.
- No provider data is cached (`no-store`).
- Place discovery does not touch check-ins.
- No keys in source.
- Nothing paid is enabled by default (`PLACES_PROVIDER=none`).

**Verification here:**
- Backend `npm run check`: typecheck ✅, lint ✅, **154/154 tests** ✅ (15 files).
- Android main sources compile against `android.jar` (API 35) with stand-ins for AndroidX and Maps classes: 0 errors.
- **57/57** Android JVM unit tests pass.
- The 15 instrumented tests compile against stand-ins. They were **not run**.

**Owner must run:** `./gradlew assembleDebug lintDebug testDebugUnitTest connectedDebugAndroidTest`. Gradle, aapt2 and lint were not run in this environment. The previous version built in Android Studio on the owner's machine; this one adds the `play-services-maps` download.

**Open question:** keep, relabel or replace the Profile "Offline" stat (D5)? It is quest-duration based, which the new brief disallows for outdoor time. It was left unchanged and flagged in the README.

## 12. Nearby Places fix and quest images (2026-12-04)

**What I found:**
- The stack is unchanged: Java/XML Android, and Node/TypeScript + Fastify + PostgreSQL.
- There is no Git repository in the project folder, so there's no Git status to preserve. Only the owner's `.env`, `local.properties`, `.pgdata` and IDE files were left alone.
- The owner's `backend/.env` selects `PLACES_PROVIDER=google`, but `GOOGLE_PLACES_API_KEY` holds a short placeholder, not a Google key. The value was never printed or copied into the repo.
- Before this change, the app showed "not set up" or a generic error. It also asked for location first.

**Nearby Places changes:**
- **`GET /places/status`:**
  - Returns `{ enabled, provider, attribution, reason }` and never calls the provider.
  - A missing or placeholder key (not 39 characters starting with `AIza`) now yields a misconfigured provider: status `reason: "misconfigured"`, searches return 503 `PLACES_MISCONFIGURED`, and no request goes to Google.
  - When Google answers 400/401/403, that also maps to `PLACES_MISCONFIGURED`; other failures map to 502.
- **The app checks status first:**
  - When search is unavailable, it hides "Use my location" (no pointless permission prompt).
  - It never tells the user to change app settings for a server problem, and offers "Search in my maps app" instead.
  - Disabled, misconfigured, upstream failure, rate limit, offline, permission denied, no location fix and no results each have their own message.
- **Kept as before:** fake providers in tests, the per-user rate limit, the minimal field mask, `no-store`, coordinates left out of logs, and the honour-system check-ins.

**Quest images:**
- There are 17 original illustrations plus a fallback, drawn from code in `tools/quest-art` (no image-generation model, stock photo or remote URL).
- They are 960×540 WebP, about 190 KB in total, in `res/drawable-nodpi`.
- Every seed quest has its own `imageKey`, listed in `QUEST_IMAGE_KEYS`; the seed now always sets it. The Android `Icons.questPhoto` maps each key, and unknown keys fall back to `quest_default`.
- There is no migration: the `image_key` column already existed. Re-running the seed updates existing databases.

**Verification:**
- Backend `npm run check`: **164/164 tests**, plus typecheck and lint, with OpenAPI regenerated and fixtures re-exported.
- Android main, unit-test and instrumented-test sources compile against `android.jar` and stand-ins.
- **66/66** JVM unit tests pass.
- The 20 instrumented tests were not run (they need an emulator).
- Gradle, aapt2 and lint were not run here.

## 13. Free OpenStreetMap map and places option (2026-12-04)

**Before:** place search worked only with Google (`google`) or not at all (`none`). The map was the Google Maps SDK, shown only with an Android key. The owner's `.env` selects `google` with a placeholder key, so the screen said setup needs attention.

**Added (Option 1, no keys or billing):**
- **Backend `PLACES_PROVIDER=osm`:** an Overpass-backed `PlacesProvider` (`src/places/overpass.ts`).
  - Searches parks, gardens, nature reserves, national parks, trailheads, hiking routes, beaches, campgrounds and picnic sites.
  - Covers nodes, ways and relations, with centres for ways and relations.
  - Always bounded: a radius up to 10 km, or a box up to 0.25° per side.
  - The user's name filter is allowlisted and escaped, and never builds query syntax.
  - Safeguards: an identifying User-Agent built from the **required** `OSM_CONTACT` (placeholder → "misconfigured", no requests), a timeout, a 2 MB response cap, one request at a time with a short queue, backoff, a daily budget (default 100, following the "divide by 100" guidance for regular use), and a 1-hour in-memory LRU cache. Only `OVERPASS_URL` is ever called (no fan-out).
  - New errors: `PLACES_BUSY` 503 (+ `Retry-After`), `PLACES_TIMEOUT` 504, `PLACES_AREA_REQUIRED` 400, `PLACES_AREA_TOO_LARGE` 400.
  - New endpoint: `GET /places/area` (visible map box). Status gains `attributionUrl` and `requiresArea`.
  - Google gained `area()` with a `locationRestriction` rectangle. The `none` behaviour is unchanged.
- **Android:** MapLibre Native `11.13.5` (OpenGL ES, compatible with AGP 8.10.1, compileSdk 35, Java 11, minSdk 26) with OpenFreeMap's `liberty` style.
  - The renderer follows the provider: OSM → MapLibre; Google → a Google map only with `MAPS_API_KEY`, otherwise a list. Google results never go on the OpenFreeMap map.
  - **Search this area** (no location needed), name search within the visible map, markers in sync with an accessible result list (selection highlights both, centres the map and is announced), and a separate **Open** button per result.
  - Persistent credits under the map, with MapLibre's attribution button and logo left on. The results list shows "© OpenStreetMap contributors", linked to the ODbL copyright page.
  - Lifecycle is forwarded in full (start/resume/pause/stop/low-memory/save/destroy), including catch-up when the map attaches after the status call. The renderer drops its listeners and views in `onDestroy`.
  - No automatic retries. Busy and timeout get their own messages.
  - Location is unchanged: approximate, foreground, on tap, one fix, no background access.
  - Map style URL and default position are configurable in `local.properties` (`touchgrass.mapStyleUrl`, `touchgrass.mapDefaultLat`, `touchgrass.mapDefaultLng`). The build rejects `tile.openstreetmap.org`.

**Verification:**
- Backend `npm run check`: typecheck, lint and **186/186 tests** (16 files). Overpass is always mocked (`test/overpass.test.ts`). OpenAPI is regenerated and fixtures re-exported.
- Android main, unit-test and instrumented-test sources compile against `android.jar` and stand-ins for AndroidX, Google Maps and MapLibre. The MapLibre stand-ins mirror the 11.x API, because Maven Central is unreachable here.
- **88/88** JVM unit tests pass.
- The 32 instrumented tests (12 new, using a fake map renderer) were **not run**: they need an emulator.
- Gradle, aapt2, lint and a real MapLibre render were **not run here**.

**Owner must:**
1. Set `PLACES_PROVIDER=osm` and a real `OSM_CONTACT` in `backend/.env`, then restart the API.
2. Run `./gradlew assembleDebug testDebugUnitTest connectedDebugAndroidTest` (the first build downloads MapLibre).
