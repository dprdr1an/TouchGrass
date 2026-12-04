import { sql, type Kysely } from 'kysely';

/**
 * Progress dashboard, self-reported outdoor sessions and community challenges.
 * Forward-only, like 0001.
 *
 * Outdoor time is SELF-REPORTED: the user starts and stops a session timer. Nothing here
 * infers outdoor time from quests, XP or location.
 */
const statements: string[] = [
  // New ledger event types (PostgreSQL 12+ allows ADD VALUE inside the migration transaction;
  // the values are first used by later transactions).
  `ALTER TYPE activity_type ADD VALUE IF NOT EXISTS 'outdoor_session_finished'`,
  `ALTER TYPE activity_type ADD VALUE IF NOT EXISTS 'challenge_joined'`,

  // Personal weekly goal for self-reported outdoor time (default 2 hours).
  `ALTER TABLE users ADD COLUMN weekly_outdoor_goal_minutes integer NOT NULL DEFAULT 120
     CONSTRAINT users_weekly_goal_range CHECK (weekly_outdoor_goal_minutes BETWEEN 15 AND 2520)`,

  `CREATE TYPE outdoor_session_status AS ENUM ('active', 'finished', 'abandoned')`,
  `CREATE TABLE outdoor_sessions (
     id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
     user_id          uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
     status           outdoor_session_status NOT NULL DEFAULT 'active',
     started_at       timestamptz NOT NULL,
     ended_at         timestamptz NULL,
     credited_seconds integer NULL,
     start_local_date date NOT NULL,
     created_at       timestamptz NOT NULL DEFAULT now(),
     updated_at       timestamptz NOT NULL DEFAULT now(),
     CONSTRAINT outdoor_sessions_status_fields CHECK (
       (status = 'active' AND ended_at IS NULL AND credited_seconds IS NULL)
    OR (status IN ('finished', 'abandoned') AND ended_at IS NOT NULL AND credited_seconds IS NOT NULL)
     ),
     CONSTRAINT outdoor_sessions_end_after_start CHECK (ended_at IS NULL OR ended_at >= started_at),
     CONSTRAINT outdoor_sessions_credit_range CHECK (credited_seconds IS NULL OR credited_seconds BETWEEN 0 AND 28800)
   )`,
  `CREATE TRIGGER outdoor_sessions_updated_at BEFORE UPDATE ON outdoor_sessions FOR EACH ROW EXECUTE FUNCTION set_updated_at()`,
  // At most one running session per user.
  `CREATE UNIQUE INDEX outdoor_sessions_one_active_idx ON outdoor_sessions (user_id) WHERE status = 'active'`,
  `CREATE INDEX outdoor_sessions_user_date_idx ON outdoor_sessions (user_id, start_local_date)`,
  `CREATE INDEX outdoor_sessions_user_started_idx ON outdoor_sessions (user_id, started_at DESC)`,

  `CREATE TYPE challenge_metric AS ENUM ('quests_completed', 'xp_earned', 'outdoor_minutes')`,
  `CREATE TABLE challenges (
     id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
     slug         text NOT NULL,
     title        text NOT NULL,
     description  text NOT NULL,
     image_key    text NOT NULL DEFAULT 'hike',
     metric       challenge_metric NOT NULL,
     metric_param text NULL,
     target       integer NOT NULL CHECK (target BETWEEN 1 AND 1000000),
     starts_at    timestamptz NOT NULL,
     ends_at      timestamptz NOT NULL,
     is_active    boolean NOT NULL DEFAULT true,
     created_at   timestamptz NOT NULL DEFAULT now(),
     updated_at   timestamptz NOT NULL DEFAULT now(),
     CONSTRAINT challenges_slug_key UNIQUE (slug),
     CONSTRAINT challenges_slug_format CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
     CONSTRAINT challenges_window CHECK (ends_at > starts_at)
   )`,
  `CREATE TRIGGER challenges_updated_at BEFORE UPDATE ON challenges FOR EACH ROW EXECUTE FUNCTION set_updated_at()`,
  `CREATE INDEX challenges_active_window_idx ON challenges (is_active, starts_at, ends_at)`,

  // One row per (challenge, user). Leaving sets left_at; rejoining clears it and keeps the
  // original joined_at, so leave/rejoin can't reset or inflate progress.
  `CREATE TABLE challenge_memberships (
     challenge_id uuid NOT NULL REFERENCES challenges (id) ON DELETE RESTRICT,
     user_id      uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
     joined_at    timestamptz NOT NULL,
     left_at      timestamptz NULL,
     created_at   timestamptz NOT NULL DEFAULT now(),
     PRIMARY KEY (challenge_id, user_id)
   )`,
  `CREATE INDEX challenge_memberships_user_idx ON challenge_memberships (user_id) WHERE left_at IS NULL`,
  `CREATE INDEX challenge_memberships_active_idx ON challenge_memberships (challenge_id) WHERE left_at IS NULL`,
  `ALTER TABLE activity_events ADD COLUMN challenge_id uuid NULL REFERENCES challenges (id) ON DELETE RESTRICT`,
];

// eslint-disable-next-line @typescript-eslint/no-explicit-any
export async function up(db: Kysely<any>): Promise<void> {
  for (const statement of statements) {
    await sql.raw(statement).execute(db);
  }
}
