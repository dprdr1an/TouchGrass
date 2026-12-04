import { sql, type Kysely } from 'kysely';

/**
 * Initial Touch Grass schema. Forward-only: there is deliberately no `down`, since rolling back
 * a production schema means restoring a backup (see backend/README.md, "Migrations").
 *
 * All timestamps are timestamptz (stored UTC). `completion_local_date` is a plain date that
 * records the calendar day in the user's timezone at the moment of completion.
 */
const statements: string[] = [
  `CREATE TYPE quest_category AS ENUM ('Outdoors', 'Social', 'Creative', 'Fitness', 'Food', 'Relax')`,
  `CREATE TYPE quest_difficulty AS ENUM ('Easy', 'Medium', 'Hard')`,
  `CREATE TYPE user_status AS ENUM ('active', 'disabled')`,
  `CREATE TYPE user_quest_status AS ENUM ('active', 'completed', 'expired')`,
  `CREATE TYPE activity_type AS ENUM ('quest_accepted', 'quest_completed', 'quest_expired', 'achievement_unlocked', 'level_up')`,
  `CREATE TYPE achievement_criteria AS ENUM ('quests_completed', 'distinct_quests_completed', 'streak_days',
     'category_completed', 'group_quests_completed', 'early_check_in', 'night_check_in', 'hours_on_quests', 'level_reached')`,
  `CREATE TYPE notification_type AS ENUM ('welcome', 'quest_completed', 'quest_expired', 'achievement_unlocked', 'level_up')`,

  `CREATE FUNCTION set_updated_at() RETURNS trigger LANGUAGE plpgsql AS $$
   BEGIN NEW.updated_at = now(); RETURN NEW; END $$`,

  `CREATE TABLE users (
     id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
     email         text NOT NULL,
     password_hash text NOT NULL,
     first_name    text NOT NULL,
     last_name     text NULL,
     timezone      text NOT NULL,
     avatar_url    text NULL,
     status        user_status NOT NULL DEFAULT 'active',
     created_at    timestamptz NOT NULL DEFAULT now(),
     updated_at    timestamptz NOT NULL DEFAULT now(),
     CONSTRAINT users_email_key UNIQUE (email),
     CONSTRAINT users_email_normalized CHECK (email = lower(btrim(email)) AND length(email) BETWEEN 3 AND 254),
     CONSTRAINT users_first_name_len CHECK (length(first_name) BETWEEN 1 AND 50),
     CONSTRAINT users_last_name_len CHECK (last_name IS NULL OR length(last_name) BETWEEN 1 AND 50),
     CONSTRAINT users_timezone_len CHECK (length(timezone) BETWEEN 1 AND 64)
   )`,
  `CREATE TRIGGER users_updated_at BEFORE UPDATE ON users FOR EACH ROW EXECUTE FUNCTION set_updated_at()`,

  `CREATE TABLE refresh_tokens (
     id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
     user_id     uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
     family_id   uuid NOT NULL,
     token_hash  text NOT NULL,
     expires_at  timestamptz NOT NULL,
     revoked_at  timestamptz NULL,
     replaced_by uuid NULL REFERENCES refresh_tokens (id) ON DELETE SET NULL,
     created_at  timestamptz NOT NULL DEFAULT now(),
     CONSTRAINT refresh_tokens_hash_key UNIQUE (token_hash)
   )`,
  `CREATE INDEX refresh_tokens_user_idx ON refresh_tokens (user_id)`,
  `CREATE INDEX refresh_tokens_family_idx ON refresh_tokens (family_id)`,

  `CREATE TABLE quests (
     id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
     slug                    text NOT NULL,
     title                   text NOT NULL,
     description             text NOT NULL,
     category                quest_category NOT NULL,
     difficulty              quest_difficulty NOT NULL,
     xp_reward               integer NOT NULL,
     duration_minutes        integer NOT NULL,
     distance_label          text NOT NULL,
     location_label          text NOT NULL,
     is_at_home              boolean NOT NULL DEFAULT false,
     is_group                boolean NOT NULL DEFAULT false,
     availability_label      text NULL,
     completion_window_hours integer NULL,
     tip                     text NOT NULL,
     image_key               text NOT NULL DEFAULT 'hike',
     is_active               boolean NOT NULL DEFAULT true,
     featured_rank           integer NULL,
     created_at              timestamptz NOT NULL DEFAULT now(),
     updated_at              timestamptz NOT NULL DEFAULT now(),
     CONSTRAINT quests_slug_key UNIQUE (slug),
     CONSTRAINT quests_slug_format CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
     CONSTRAINT quests_xp_range CHECK (xp_reward BETWEEN 1 AND 10000),
     CONSTRAINT quests_duration_range CHECK (duration_minutes BETWEEN 1 AND 1440),
     CONSTRAINT quests_window_range CHECK (completion_window_hours IS NULL OR completion_window_hours BETWEEN 1 AND 720)
   )`,
  `CREATE TRIGGER quests_updated_at BEFORE UPDATE ON quests FOR EACH ROW EXECUTE FUNCTION set_updated_at()`,
  `CREATE INDEX quests_active_category_idx ON quests (is_active, category)`,
  `CREATE INDEX quests_difficulty_idx ON quests (difficulty)`,
  `CREATE INDEX quests_duration_idx ON quests (duration_minutes)`,
  `CREATE INDEX quests_featured_idx ON quests (featured_rank) WHERE featured_rank IS NOT NULL`,

  `CREATE TABLE quest_steps (
     quest_id uuid NOT NULL REFERENCES quests (id) ON DELETE CASCADE,
     position integer NOT NULL CHECK (position >= 1),
     body     text NOT NULL,
     PRIMARY KEY (quest_id, position)
   )`,

  `CREATE TABLE user_quests (
     id                    uuid PRIMARY KEY DEFAULT gen_random_uuid(),
     user_id               uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
     quest_id              uuid NOT NULL REFERENCES quests (id) ON DELETE RESTRICT,
     status                user_quest_status NOT NULL DEFAULT 'active',
     accepted_at           timestamptz NOT NULL DEFAULT now(),
     due_at                timestamptz NOT NULL,
     completed_at          timestamptz NULL,
     expired_at            timestamptz NULL,
     xp_awarded            integer NULL CHECK (xp_awarded >= 0),
     minutes_credited      integer NULL CHECK (minutes_credited >= 0),
     completion_local_date date NULL,
     created_at            timestamptz NOT NULL DEFAULT now(),
     updated_at            timestamptz NOT NULL DEFAULT now(),
     CONSTRAINT user_quests_due_after_accept CHECK (due_at > accepted_at),
     CONSTRAINT user_quests_status_fields CHECK (
       (status = 'active'    AND completed_at IS NULL AND expired_at IS NULL AND xp_awarded IS NULL
                             AND minutes_credited IS NULL AND completion_local_date IS NULL)
    OR (status = 'completed' AND completed_at IS NOT NULL AND expired_at IS NULL AND xp_awarded IS NOT NULL
                             AND minutes_credited IS NOT NULL AND completion_local_date IS NOT NULL)
    OR (status = 'expired'   AND expired_at IS NOT NULL AND completed_at IS NULL AND xp_awarded IS NULL
                             AND minutes_credited IS NULL AND completion_local_date IS NULL)
     )
   )`,
  `CREATE TRIGGER user_quests_updated_at BEFORE UPDATE ON user_quests FOR EACH ROW EXECUTE FUNCTION set_updated_at()`,
  // A user can hold at most one active assignment per quest.
  `CREATE UNIQUE INDEX user_quests_one_active_idx ON user_quests (user_id, quest_id) WHERE status = 'active'`,
  `CREATE INDEX user_quests_user_status_idx ON user_quests (user_id, status, accepted_at DESC)`,
  `CREATE INDEX user_quests_completed_date_idx ON user_quests (user_id, completion_local_date) WHERE status = 'completed'`,

  `CREATE TABLE achievements (
     id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
     slug           text NOT NULL,
     name           text NOT NULL,
     description    text NOT NULL,
     icon_key       text NOT NULL,
     criteria_type  achievement_criteria NOT NULL,
     threshold      integer NOT NULL CHECK (threshold > 0),
     criteria_param text NULL,
     sort_order     integer NOT NULL DEFAULT 0,
     created_at     timestamptz NOT NULL DEFAULT now(),
     updated_at     timestamptz NOT NULL DEFAULT now(),
     CONSTRAINT achievements_slug_key UNIQUE (slug),
     CONSTRAINT achievements_slug_format CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$')
   )`,
  `CREATE TRIGGER achievements_updated_at BEFORE UPDATE ON achievements FOR EACH ROW EXECUTE FUNCTION set_updated_at()`,

  `CREATE TABLE user_achievements (
     user_id        uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
     achievement_id uuid NOT NULL REFERENCES achievements (id) ON DELETE RESTRICT,
     unlocked_at    timestamptz NOT NULL DEFAULT now(),
     PRIMARY KEY (user_id, achievement_id)
   )`,

  `CREATE TABLE activity_events (
     id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
     user_id        uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
     type           activity_type NOT NULL,
     user_quest_id  uuid NULL REFERENCES user_quests (id) ON DELETE CASCADE,
     quest_id       uuid NULL REFERENCES quests (id) ON DELETE RESTRICT,
     achievement_id uuid NULL REFERENCES achievements (id) ON DELETE RESTRICT,
     xp_delta       integer NOT NULL DEFAULT 0 CHECK (xp_delta >= 0),
     metadata       jsonb NULL,
     created_at     timestamptz NOT NULL DEFAULT now()
   )`,
  `CREATE INDEX activity_events_user_created_idx ON activity_events (user_id, created_at DESC, id DESC)`,
  // Belt and braces: the XP ledger can hold only one completion event per assignment.
  `CREATE UNIQUE INDEX activity_events_one_completion_idx ON activity_events (user_quest_id) WHERE type = 'quest_completed'`,

  `CREATE TABLE notifications (
     id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
     user_id     uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
     type        notification_type NOT NULL,
     title       text NOT NULL,
     body        text NOT NULL,
     target_type text NULL CHECK (target_type IN ('quest', 'user_quest', 'achievements')),
     target_id   text NULL,
     read_at     timestamptz NULL,
     created_at  timestamptz NOT NULL DEFAULT now()
   )`,
  `CREATE INDEX notifications_user_created_idx ON notifications (user_id, created_at DESC, id DESC)`,
  `CREATE INDEX notifications_user_unread_idx ON notifications (user_id) WHERE read_at IS NULL`,
];

// eslint-disable-next-line @typescript-eslint/no-explicit-any
export async function up(db: Kysely<any>): Promise<void> {
  for (const statement of statements) {
    await sql.raw(statement).execute(db);
  }
}
