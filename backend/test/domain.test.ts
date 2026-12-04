import { describe, expect, it } from 'vitest';
import { levelFor, offlineHours, titleFor } from '../src/domain/progression.js';
import { currentStreak } from '../src/domain/streak.js';
import { addDays, canonicalTimeZone, endOfLocalDay, localDate, localHour, startOfLocalDay } from '../src/domain/time.js';

describe('levels (D3)', () => {
  it.each([
    [0, 1, 0],
    [999, 1, 999],
    [1000, 2, 0],
    [2680, 3, 680],
    [9999, 10, 999],
  ])('%i XP -> level %i with %i into level', (xp, level, into) => {
    const info = levelFor(xp);
    expect(info.level).toBe(level);
    expect(info.xpIntoLevel).toBe(into);
    expect(info.xpPerLevel).toBe(1000);
  });

  it('never goes below level 1', () => expect(levelFor(-50).level).toBe(1));

  it('titles by level band', () => {
    expect(titleFor(1)).toBe('Explorer');
    expect(titleFor(5)).toBe('Trailblazer');
    expect(titleFor(9)).toBe('Trailblazer');
    expect(titleFor(10)).toBe('Pathfinder');
  });

  it('offline hours floor quest minutes (D5)', () => {
    expect(offlineHours(0)).toBe(0);
    expect(offlineHours(59)).toBe(0);
    expect(offlineHours(150)).toBe(2);
  });
});

describe('timezones', () => {
  it('canonicalises valid zones and rejects junk', () => {
    expect(canonicalTimeZone('Asia/Manila')).toBe('Asia/Manila');
    expect(canonicalTimeZone('UTC')).toBe('UTC');
    expect(canonicalTimeZone('Not/AZone')).toBeNull();
    expect(canonicalTimeZone('')).toBeNull();
  });

  it('computes local dates across the date line', () => {
    const instant = new Date('2026-03-01T17:30:00Z'); // 01:30 on Mar 2 in Manila (UTC+8)
    expect(localDate(instant, 'Asia/Manila')).toBe('2026-03-02');
    expect(localDate(instant, 'America/Los_Angeles')).toBe('2026-03-01');
    expect(localHour(instant, 'Asia/Manila')).toBe(1);
  });

  it('adds days over month and leap-year boundaries', () => {
    expect(addDays('2028-02-28', 1)).toBe('2028-02-29');
    expect(addDays('2026-03-01', -1)).toBe('2026-02-28');
    expect(addDays('2026-12-31', 1)).toBe('2027-01-01');
  });

  it('finds local midnight, including on DST-change days', () => {
    expect(startOfLocalDay('2026-03-02', 'Asia/Manila').toISOString()).toBe('2026-03-01T16:00:00.000Z');
    // US DST starts 2026-03-08: midnight is still PST (UTC-8); the next midnight is PDT (UTC-7).
    expect(startOfLocalDay('2026-03-08', 'America/Los_Angeles').toISOString()).toBe('2026-03-08T08:00:00.000Z');
    expect(startOfLocalDay('2026-03-09', 'America/Los_Angeles').toISOString()).toBe('2026-03-09T07:00:00.000Z');
  });

  it('end of local day is 23:59 local', () => {
    const end = endOfLocalDay(new Date('2026-03-02T02:00:00Z'), 'Asia/Manila'); // 10:00 local
    expect(end.toISOString()).toBe('2026-03-02T15:59:00.000Z');
  });
});

describe('streak policy', () => {
  const today = '2026-03-10';
  it('is 0 with no completions', () => expect(currentStreak([], today)).toBe(0));
  it('counts a run ending today', () => expect(currentStreak(['2026-03-10', '2026-03-09', '2026-03-08'], today)).toBe(3));
  it('stays alive through today if yesterday counted', () => expect(currentStreak(['2026-03-09', '2026-03-08'], today)).toBe(2));
  it('resets after a fully missed day', () => expect(currentStreak(['2026-03-08', '2026-03-07'], today)).toBe(0));
  it('ignores repeats and older runs', () =>
    expect(currentStreak(['2026-03-10', '2026-03-10', '2026-03-09', '2026-03-06', '2026-03-05'], today)).toBe(2));
  it('crosses month boundaries', () => expect(currentStreak(['2026-03-01', '2026-02-28', '2026-02-27'], '2026-03-01')).toBe(3));
});
