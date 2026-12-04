import { describe, expect, it } from 'vitest';
import { goalLabel, progressWindow, challengeStatus } from '../src/domain/challenges.js';
import { creditedSeconds, isAbandoned, MAX_CREDITED_SECONDS, toMinutes } from '../src/domain/outdoor.js';
import { isValidDate, isoWeekday, weekContaining } from '../src/domain/time.js';

describe('outdoor session rules', () => {
  const start = new Date('2026-03-02T02:00:00Z');
  it('credits elapsed time, capped at 8 hours, never negative', () => {
    expect(creditedSeconds(start, new Date(start.getTime() + 90 * 60_000))).toBe(5400);
    expect(creditedSeconds(start, new Date(start.getTime() + 10 * 3600_000))).toBe(MAX_CREDITED_SECONDS);
    expect(creditedSeconds(start, new Date(start.getTime() - 1000))).toBe(0);
  });
  it('treats sessions running over 12 hours as abandoned', () => {
    expect(isAbandoned(start, new Date(start.getTime() + 12 * 3600_000))).toBe(false);
    expect(isAbandoned(start, new Date(start.getTime() + 12 * 3600_000 + 1000))).toBe(true);
  });
  it('rounds down to whole minutes', () => {
    expect(toMinutes(59)).toBe(0);
    expect(toMinutes(119)).toBe(1);
  });
});

describe('weeks', () => {
  it('runs Monday to Sunday', () => {
    expect(isoWeekday('2026-03-02')).toBe(1); // Monday
    expect(isoWeekday('2026-03-08')).toBe(7); // Sunday
    expect(weekContaining('2026-03-08')).toMatchObject({ start: '2026-03-02', end: '2026-03-08' });
    expect(weekContaining('2026-03-09').start).toBe('2026-03-09');
    expect(weekContaining('2026-01-01')).toMatchObject({ start: '2025-12-29', end: '2026-01-04' });
    expect(weekContaining('2026-03-04').days).toHaveLength(7);
  });
  it('validates calendar dates', () => {
    expect(isValidDate('2026-02-28')).toBe(true);
    expect(isValidDate('2026-02-30')).toBe(false);
    expect(isValidDate('26-02-01')).toBe(false);
  });
});

describe('challenge rules', () => {
  const s = new Date('2026-03-01T00:00:00Z');
  const e = new Date('2026-03-08T00:00:00Z');
  it('derives status from the window', () => {
    expect(challengeStatus(s, e, new Date('2026-02-28T00:00:00Z'))).toBe('upcoming');
    expect(challengeStatus(s, e, new Date('2026-03-03T00:00:00Z'))).toBe('active');
    expect(challengeStatus(s, e, e)).toBe('ended');
  });
  it('counts progress from the later of join and start, until the earlier of end and now', () => {
    const joined = new Date('2026-03-03T00:00:00Z');
    expect(progressWindow(joined, s, e, new Date('2026-03-05T00:00:00Z'))).toEqual({ from: joined, to: new Date('2026-03-05T00:00:00Z') });
    expect(progressWindow(new Date('2026-02-20T00:00:00Z'), s, e, new Date('2026-03-10T00:00:00Z'))).toEqual({ from: s, to: e });
    expect(progressWindow(joined, s, e, new Date('2026-02-28T00:00:00Z'))).toBeNull();
  });
  it('labels goals honestly', () => {
    expect(goalLabel('quests_completed', 5, 'Outdoors')).toBe('Complete 5 outdoor quests');
    expect(goalLabel('xp_earned', 2000, null)).toBe('Earn 2,000 XP');
    expect(goalLabel('outdoor_minutes', 240, null)).toBe('Log 4 hours outside');
    expect(goalLabel('outdoor_minutes', 90, null)).toBe('Log 90 minutes outside');
  });
});
