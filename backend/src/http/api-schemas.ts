import { Type } from 'typebox';

/** Shared response schemas (also emitted into openapi.json). */
export const UserSchema = Type.Object(
  {
    id: Type.String({ format: 'uuid' }),
    email: Type.String(),
    firstName: Type.String(),
    lastName: Type.Union([Type.String(), Type.Null()]),
    timezone: Type.String({ examples: ['Asia/Manila'] }),
    avatarUrl: Type.Union([Type.String(), Type.Null()]),
    createdAt: Type.String({ format: 'date-time' }),
  },
  { $id: 'User' },
);

export const StatsSchema = Type.Object(
  {
    totalXp: Type.Integer(),
    level: Type.Integer(),
    levelTitle: Type.String(),
    xpIntoLevel: Type.Integer(),
    xpPerLevel: Type.Integer(),
    streakDays: Type.Integer(),
    questsCompleted: Type.Integer(),
    offlineHours: Type.Integer({ description: 'Estimated hours on completed quests (floored)' }),
  },
  { $id: 'Stats' },
);

export const ProfileSchema = Type.Object(
  {
    id: Type.String({ format: 'uuid' }),
    email: Type.String(),
    firstName: Type.String(),
    lastName: Type.Union([Type.String(), Type.Null()]),
    timezone: Type.String(),
    avatarUrl: Type.Union([Type.String(), Type.Null()]),
    createdAt: Type.String({ format: 'date-time' }),
    stats: Type.Ref('Stats'),
  },
  { $id: 'Profile' },
);

export const TokensSchema = Type.Object(
  {
    tokenType: Type.Literal('Bearer'),
    accessToken: Type.String(),
    accessTokenExpiresAt: Type.String({ format: 'date-time' }),
    refreshToken: Type.String(),
    refreshTokenExpiresAt: Type.String({ format: 'date-time' }),
  },
  { $id: 'Tokens' },
);

export const AuthResponseSchema = Type.Object(
  { user: Type.Ref('User'), tokens: Type.Ref('Tokens') },
  { $id: 'AuthResponse' },
);

export const SHARED_SCHEMAS: object[] = [UserSchema, StatsSchema, ProfileSchema, TokensSchema, AuthResponseSchema];

const Nullable = <T extends ReturnType<typeof Type.String> | ReturnType<typeof Type.Integer>>(t: T) => Type.Union([t, Type.Null()]);

export const QuestSchema = Type.Object(
  {
    id: Type.String({ format: 'uuid' }),
    slug: Type.String(),
    title: Type.String(),
    description: Type.String(),
    category: Type.String({ examples: ['Outdoors'] }),
    difficulty: Type.String({ examples: ['Easy'] }),
    xpReward: Type.Integer(),
    durationMinutes: Type.Integer(),
    distanceLabel: Type.String({ description: 'Display text (demo data in the dev seed)' }),
    locationLabel: Type.String({ description: 'Display text (demo data in the dev seed)' }),
    isAtHome: Type.Boolean(),
    isGroup: Type.Boolean(),
    availabilityLabel: Nullable(Type.String()),
    completionWindowHours: Nullable(Type.Integer()),
    tip: Type.String(),
    imageKey: Type.String({ description: 'Client maps to a bundled image; unknown keys use the default photo' }),
    featured: Type.Boolean(),
    myStatus: Type.Union([Type.Literal('active'), Type.Null()], { description: 'Only set for signed-in callers' }),
  },
  { $id: 'Quest' },
);

export const AssignmentRefSchema = Type.Object(
  {
    id: Type.String({ format: 'uuid' }),
    status: Type.Literal('active'),
    acceptedAt: Type.String({ format: 'date-time' }),
    dueAt: Type.String({ format: 'date-time' }),
  },
  { $id: 'AssignmentRef' },
);

export const QuestDetailSchema = Type.Object(
  {
    quest: Type.Ref('Quest'),
    steps: Type.Array(Type.String()),
    myAssignment: Type.Union([Type.Ref('AssignmentRef'), Type.Null()]),
  },
  { $id: 'QuestDetail' },
);

export const UserQuestSchema = Type.Object(
  {
    id: Type.String({ format: 'uuid' }),
    status: Type.Union([Type.Literal('active'), Type.Literal('completed'), Type.Literal('expired')]),
    acceptedAt: Type.String({ format: 'date-time' }),
    dueAt: Type.String({ format: 'date-time' }),
    completedAt: Nullable(Type.String({ format: 'date-time' })),
    expiredAt: Nullable(Type.String({ format: 'date-time' })),
    xpAwarded: Nullable(Type.Integer()),
    quest: Type.Ref('Quest'),
  },
  { $id: 'UserQuest' },
);

export const CheckInResultSchema = Type.Object(
  {
    userQuest: Type.Ref('UserQuest'),
    replayed: Type.Boolean({ description: 'true when this assignment was already completed; nothing new was awarded' }),
    xpAwarded: Type.Integer(),
    leveledUp: Type.Boolean(),
    unlockedAchievements: Type.Array(Type.Object({ id: Type.String({ format: 'uuid' }), slug: Type.String(), name: Type.String() })),
    stats: Type.Ref('Stats'),
  },
  { $id: 'CheckInResult' },
);

export const AchievementSchema = Type.Object(
  {
    id: Type.String({ format: 'uuid' }),
    slug: Type.String(),
    name: Type.String(),
    description: Type.String(),
    iconKey: Type.String(),
    unlocked: Type.Boolean(),
    unlockedAt: Nullable(Type.String({ format: 'date-time' })),
  },
  { $id: 'Achievement' },
);

export const NotificationSchema = Type.Object(
  {
    id: Type.String({ format: 'uuid' }),
    type: Type.String(),
    title: Type.String(),
    body: Type.String(),
    targetType: Type.Union([Type.Literal('quest'), Type.Literal('user_quest'), Type.Literal('achievements'), Type.Null()]),
    targetId: Nullable(Type.String()),
    read: Type.Boolean(),
    readAt: Nullable(Type.String({ format: 'date-time' })),
    createdAt: Type.String({ format: 'date-time' }),
  },
  { $id: 'Notification' },
);

export const ActivitySchema = Type.Object(
  {
    id: Type.String({ format: 'uuid' }),
    type: Type.String(),
    xpDelta: Type.Integer(),
    createdAt: Type.String({ format: 'date-time' }),
    quest: Type.Union([Type.Object({ id: Type.String({ format: 'uuid' }), title: Type.String() }), Type.Null()]),
    achievement: Type.Union([Type.Object({ id: Type.String({ format: 'uuid' }), name: Type.String() }), Type.Null()]),
    level: Nullable(Type.Integer()),
  },
  { $id: 'Activity' },
);

SHARED_SCHEMAS.push(QuestSchema, AssignmentRefSchema, QuestDetailSchema, UserQuestSchema, CheckInResultSchema, AchievementSchema, NotificationSchema, ActivitySchema);
