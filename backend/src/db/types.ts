import type { ColumnType, Generated, Insertable, Selectable } from 'kysely';

/** timestamptz: read as Date, written as Date/ISO string, defaulted by the DB on insert. */
type CreatedAt = ColumnType<Date, Date | string | undefined, never>;
type UpdatedAt = ColumnType<Date, Date | string | undefined, Date | string>;
type Timestamp = ColumnType<Date, Date | string, Date | string>;
type NullableTimestamp = ColumnType<Date | null, Date | string | null | undefined, Date | string | null>;

export const QUEST_CATEGORIES = ['Outdoors', 'Social', 'Creative', 'Fitness', 'Food', 'Relax'] as const;
export const DIFFICULTIES = ['Easy', 'Medium', 'Hard'] as const;
export const USER_QUEST_STATUSES = ['active', 'completed', 'expired'] as const;
export const ACTIVITY_TYPES = [
  'quest_accepted',
  'quest_completed',
  'quest_expired',
  'achievement_unlocked',
  'level_up',
  'outdoor_session_finished',
  'challenge_joined',
] as const;
export const OUTDOOR_SESSION_STATUSES = ['active', 'finished', 'abandoned'] as const;
export const CHALLENGE_METRICS = ['quests_completed', 'xp_earned', 'outdoor_minutes'] as const;
export const CRITERIA_TYPES = [
  'quests_completed',
  'distinct_quests_completed',
  'streak_days',
  'category_completed',
  'group_quests_completed',
  'early_check_in',
  'night_check_in',
  'hours_on_quests',
  'level_reached',
] as const;
export const NOTIFICATION_TYPES = [
  'welcome',
  'quest_completed',
  'quest_expired',
  'achievement_unlocked',
  'level_up',
] as const;
export const NOTIFICATION_TARGETS = ['quest', 'user_quest', 'achievements'] as const;

export type QuestCategory = (typeof QUEST_CATEGORIES)[number];
export type Difficulty = (typeof DIFFICULTIES)[number];
export type UserQuestStatus = (typeof USER_QUEST_STATUSES)[number];
export type ActivityType = (typeof ACTIVITY_TYPES)[number];
export type CriteriaType = (typeof CRITERIA_TYPES)[number];
export type NotificationType = (typeof NOTIFICATION_TYPES)[number];
export type NotificationTarget = (typeof NOTIFICATION_TARGETS)[number];
export type OutdoorSessionStatus = (typeof OUTDOOR_SESSION_STATUSES)[number];
export type ChallengeMetric = (typeof CHALLENGE_METRICS)[number];

export interface UsersTable {
  id: Generated<string>;
  email: string;
  password_hash: string;
  first_name: string;
  last_name: string | null;
  timezone: string;
  avatar_url: string | null;
  status: Generated<'active' | 'disabled'>;
  weekly_outdoor_goal_minutes: Generated<number>;
  created_at: CreatedAt;
  updated_at: UpdatedAt;
}

export interface RefreshTokensTable {
  id: Generated<string>;
  user_id: string;
  family_id: string;
  token_hash: string;
  expires_at: Timestamp;
  revoked_at: NullableTimestamp;
  replaced_by: string | null;
  created_at: CreatedAt;
}

export interface QuestsTable {
  id: Generated<string>;
  slug: string;
  title: string;
  description: string;
  category: QuestCategory;
  difficulty: Difficulty;
  xp_reward: number;
  duration_minutes: number;
  distance_label: string;
  location_label: string;
  is_at_home: Generated<boolean>;
  is_group: Generated<boolean>;
  availability_label: string | null;
  completion_window_hours: number | null;
  tip: string;
  image_key: Generated<string>;
  is_active: Generated<boolean>;
  featured_rank: number | null;
  created_at: CreatedAt;
  updated_at: UpdatedAt;
}

export interface QuestStepsTable {
  quest_id: string;
  position: number;
  body: string;
}

export interface UserQuestsTable {
  id: Generated<string>;
  user_id: string;
  quest_id: string;
  status: Generated<UserQuestStatus>;
  accepted_at: ColumnType<Date, Date | string | undefined, never>;
  due_at: Timestamp;
  completed_at: NullableTimestamp;
  expired_at: NullableTimestamp;
  xp_awarded: number | null;
  minutes_credited: number | null;
  /** Calendar date (YYYY-MM-DD) in the user's timezone at completion. Returned as a string. */
  completion_local_date: string | null;
  created_at: CreatedAt;
  updated_at: UpdatedAt;
}

export interface AchievementsTable {
  id: Generated<string>;
  slug: string;
  name: string;
  description: string;
  icon_key: string;
  criteria_type: CriteriaType;
  threshold: number;
  criteria_param: string | null;
  sort_order: Generated<number>;
  created_at: CreatedAt;
  updated_at: UpdatedAt;
}

export interface UserAchievementsTable {
  user_id: string;
  achievement_id: string;
  unlocked_at: CreatedAt;
}

export interface ActivityEventsTable {
  id: Generated<string>;
  user_id: string;
  type: ActivityType;
  user_quest_id: string | null;
  quest_id: string | null;
  achievement_id: string | null;
  challenge_id: ColumnType<string | null, string | null | undefined, string | null>;
  xp_delta: Generated<number>;
  metadata: ColumnType<Record<string, unknown> | null, string | null | undefined, string | null>;
  created_at: CreatedAt;
}

export interface NotificationsTable {
  id: Generated<string>;
  user_id: string;
  type: NotificationType;
  title: string;
  body: string;
  target_type: NotificationTarget | null;
  target_id: string | null;
  read_at: NullableTimestamp;
  created_at: CreatedAt;
}

export interface OutdoorSessionsTable {
  id: Generated<string>;
  user_id: string;
  status: Generated<OutdoorSessionStatus>;
  started_at: Timestamp;
  ended_at: NullableTimestamp;
  credited_seconds: number | null;
  /** 'YYYY-MM-DD' in the user's timezone when the session started. */
  start_local_date: string;
  created_at: CreatedAt;
  updated_at: UpdatedAt;
}

export interface ChallengesTable {
  id: Generated<string>;
  slug: string;
  title: string;
  description: string;
  image_key: Generated<string>;
  metric: ChallengeMetric;
  metric_param: string | null;
  target: number;
  starts_at: Timestamp;
  ends_at: Timestamp;
  is_active: Generated<boolean>;
  created_at: CreatedAt;
  updated_at: UpdatedAt;
}

export interface ChallengeMembershipsTable {
  challenge_id: string;
  user_id: string;
  joined_at: Timestamp;
  left_at: NullableTimestamp;
  created_at: CreatedAt;
}

export interface DB {
  users: UsersTable;
  refresh_tokens: RefreshTokensTable;
  quests: QuestsTable;
  quest_steps: QuestStepsTable;
  user_quests: UserQuestsTable;
  achievements: AchievementsTable;
  user_achievements: UserAchievementsTable;
  activity_events: ActivityEventsTable;
  notifications: NotificationsTable;
  outdoor_sessions: OutdoorSessionsTable;
  challenges: ChallengesTable;
  challenge_memberships: ChallengeMembershipsTable;
}

export type UserRow = Selectable<UsersTable>;
export type QuestRow = Selectable<QuestsTable>;
export type NewQuest = Insertable<QuestsTable>;
export type UserQuestRow = Selectable<UserQuestsTable>;
export type AchievementRow = Selectable<AchievementsTable>;
export type NotificationRow = Selectable<NotificationsTable>;
export type ActivityEventRow = Selectable<ActivityEventsTable>;
export type OutdoorSessionRow = Selectable<OutdoorSessionsTable>;
export type ChallengeRow = Selectable<ChallengesTable>;
export type ChallengeMembershipRow = Selectable<ChallengeMembershipsTable>;
