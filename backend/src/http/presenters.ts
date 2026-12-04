import type { UserStats } from '../services/stats-service.js';
import type { NotificationRow, QuestRow, UserQuestRow, UserRow } from '../db/types.js';
import type { MyAssignment } from '../services/quest-service.js';
import { goalLabel } from '../domain/challenges.js';
import type { CheckInResult } from '../services/quest-lifecycle-service.js';

export function presentUser(u: UserRow) {
  return {
    id: u.id,
    email: u.email,
    firstName: u.first_name,
    lastName: u.last_name,
    timezone: u.timezone,
    avatarUrl: u.avatar_url,
    createdAt: u.created_at.toISOString(),
  };
}

export function presentProfile(u: UserRow, stats: UserStats) {
  return { ...presentUser(u), weeklyOutdoorGoalMinutes: u.weekly_outdoor_goal_minutes, stats };
}


const iso = (d: Date | null) => (d ? d.toISOString() : null);

export function presentQuest(q: QuestRow, myStatus: 'active' | null = null) {
  return {
    id: q.id,
    slug: q.slug,
    title: q.title,
    description: q.description,
    category: q.category,
    difficulty: q.difficulty,
    xpReward: q.xp_reward,
    durationMinutes: q.duration_minutes,
    distanceLabel: q.distance_label,
    locationLabel: q.location_label,
    isAtHome: q.is_at_home,
    isGroup: q.is_group,
    availabilityLabel: q.availability_label,
    completionWindowHours: q.completion_window_hours,
    tip: q.tip,
    imageKey: q.image_key,
    featured: q.featured_rank !== null,
    myStatus,
  };
}

export function presentAssignmentRef(a: MyAssignment) {
  return { id: a.id, status: a.status, acceptedAt: a.acceptedAt.toISOString(), dueAt: a.dueAt.toISOString() };
}

export function presentUserQuest(uq: UserQuestRow, quest: QuestRow) {
  return {
    id: uq.id,
    status: uq.status,
    acceptedAt: uq.accepted_at.toISOString(),
    dueAt: uq.due_at.toISOString(),
    completedAt: iso(uq.completed_at),
    expiredAt: iso(uq.expired_at),
    xpAwarded: uq.xp_awarded,
    quest: presentQuest(quest, uq.status === 'active' ? 'active' : null),
  };
}

export function presentCheckIn(r: CheckInResult) {
  return {
    userQuest: presentUserQuest(r.userQuest, r.quest),
    replayed: r.replayed,
    xpAwarded: r.xpAwarded,
    leveledUp: r.leveledUp,
    unlockedAchievements: r.unlockedAchievements,
    stats: r.stats,
  };
}

export function presentNotification(n: NotificationRow) {
  return {
    id: n.id,
    type: n.type,
    title: n.title,
    body: n.body,
    targetType: n.target_type,
    targetId: n.target_id,
    read: n.read_at !== null,
    readAt: iso(n.read_at),
    createdAt: n.created_at.toISOString(),
  };
}

export function presentSession(s: import('../db/types.js').OutdoorSessionRow) {
  return {
    id: s.id,
    status: s.status,
    startedAt: s.started_at.toISOString(),
    endedAt: s.ended_at ? s.ended_at.toISOString() : null,
    creditedMinutes: s.credited_seconds === null ? null : Math.floor(s.credited_seconds / 60),
    localDate: s.start_local_date,
    capped: s.credited_seconds !== null && s.credited_seconds >= 8 * 3600,
  };
}

export function presentChallenge(v: import('../services/challenge-service.js').ChallengeView) {
  const c = v.challenge;
  return {
    id: c.id,
    slug: c.slug,
    title: c.title,
    description: c.description,
    imageKey: c.image_key,
    metric: c.metric,
    metricParam: c.metric_param,
    target: c.target,
    goalLabel: goalLabel(c.metric, c.target, c.metric_param),
    startsAt: c.starts_at.toISOString(),
    endsAt: c.ends_at.toISOString(),
    durationDays: Math.max(1, Math.round((c.ends_at.getTime() - c.starts_at.getTime()) / 86_400_000)),
    status: v.status,
    participantsCount: v.participantsCount,
    membership: v.membership ? { joinedAt: v.membership.joined_at.toISOString() } : null,
    progress: v.progress,
  };
}
