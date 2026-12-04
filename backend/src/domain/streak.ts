import { addDays } from './time.js';

/**
 * Current daily streak.
 *
 * Policy:
 * - A day counts if the user completed at least one quest that local calendar day. The local
 *   date is stored at completion time, so later timezone changes don't rewrite history.
 * - The streak is the run of consecutive counted days ending today, or ending yesterday.
 *   The streak stays alive until the user's local midnight tonight.
 * - If neither today nor yesterday counts, the streak is 0.
 * - Extra completions on a day don't add to it.
 *
 * @param completionDates distinct or repeated 'YYYY-MM-DD' strings, any order
 * @param today the user's current local date
 */
export function currentStreak(completionDates: Iterable<string>, today: string): number {
  const days = new Set(completionDates);
  let cursor: string;
  if (days.has(today)) cursor = today;
  else if (days.has(addDays(today, -1))) cursor = addDays(today, -1);
  else return 0;

  let streak = 0;
  while (days.has(cursor)) {
    streak++;
    cursor = addDays(cursor, -1);
  }
  return streak;
}
