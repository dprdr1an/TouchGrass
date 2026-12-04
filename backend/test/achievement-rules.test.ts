import { describe, expect, it } from 'vitest';
import { isUnlocked, progressValue, type AchievementMetrics } from '../src/domain/achievements.js';
import { SEED_ACHIEVEMENTS } from '../src/db/seed/data.js';

const zero: AchievementMetrics = {
  questsCompleted: 0, distinctQuestsCompleted: 0, streakDays: 0, byCategory: {}, groupQuestsCompleted: 0,
  earlyCheckIns: 0, nightCheckIns: 0, offlineHours: 0, level: 1,
};

describe('achievement rules', () => {
  it('nothing is unlocked for a brand-new user', () => {
    for (const a of SEED_ACHIEVEMENTS) {
      expect(isUnlocked({ criteriaType: a.criteriaType, threshold: a.threshold, criteriaParam: a.criteriaParam ?? null }, zero)).toBe(false);
    }
  });

  it.each([
    ['quests_completed', 1, null, { questsCompleted: 1 }],
    ['streak_days', 7, null, { streakDays: 7 }],
    ['category_completed', 10, 'Outdoors', { byCategory: { Outdoors: 10 } }],
    ['group_quests_completed', 5, null, { groupQuestsCompleted: 5 }],
    ['early_check_in', 1, null, { earlyCheckIns: 1 }],
    ['night_check_in', 3, null, { nightCheckIns: 3 }],
    ['distinct_quests_completed', 15, null, { distinctQuestsCompleted: 15 }],
    ['hours_on_quests', 100, null, { offlineHours: 100 }],
    ['level_reached', 10, null, { level: 10 }],
  ] as const)('%s unlocks exactly at its threshold', (criteriaType, threshold, criteriaParam, patch) => {
    const rule = { criteriaType, threshold, criteriaParam };
    expect(isUnlocked(rule, { ...zero, ...patch })).toBe(true);
    expect(progressValue(rule, { ...zero, ...patch })).toBe(threshold);
    const under = Object.fromEntries(
      Object.entries(patch).map(([k, v]) => [k, typeof v === 'number' ? v - 1 : Object.fromEntries(Object.entries(v as Record<string, number>).map(([c, n]) => [c, n - 1]))]),
    );
    expect(isUnlocked(rule, { ...zero, ...under })).toBe(false);
  });

  it('category badges only count their own category', () => {
    expect(isUnlocked({ criteriaType: 'category_completed', threshold: 1, criteriaParam: 'Outdoors' }, { ...zero, byCategory: { Social: 5 } })).toBe(false);
  });
});
