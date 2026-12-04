import type { CriteriaType } from '../db/types.js';

/**
 * Inputs for achievement rules. Counts include only "qualifying" completions: ones that earned
 * XP. A same-day repeat of a quest is logged in history but counts toward nothing (decision D4).
 */
export interface AchievementMetrics {
  questsCompleted: number;
  distinctQuestsCompleted: number;
  streakDays: number;
  byCategory: Record<string, number>;
  groupQuestsCompleted: number;
  earlyCheckIns: number;
  nightCheckIns: number;
  offlineHours: number;
  level: number;
}

export interface AchievementRule {
  criteriaType: CriteriaType;
  threshold: number;
  criteriaParam: string | null;
}

/** Local-hour bounds for the time-of-day badges. */
export const EARLY_BEFORE_HOUR = 7;
export const NIGHT_FROM_HOUR = 20;

export function progressValue(rule: AchievementRule, m: AchievementMetrics): number {
  switch (rule.criteriaType) {
    case 'quests_completed': return m.questsCompleted;
    case 'distinct_quests_completed': return m.distinctQuestsCompleted;
    case 'streak_days': return m.streakDays;
    case 'category_completed': return rule.criteriaParam ? (m.byCategory[rule.criteriaParam] ?? 0) : 0;
    case 'group_quests_completed': return m.groupQuestsCompleted;
    case 'early_check_in': return m.earlyCheckIns;
    case 'night_check_in': return m.nightCheckIns;
    case 'hours_on_quests': return m.offlineHours;
    case 'level_reached': return m.level;
  }
}

export function isUnlocked(rule: AchievementRule, m: AchievementMetrics): boolean {
  return progressValue(rule, m) >= rule.threshold;
}
