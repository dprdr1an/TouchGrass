/**
 * Self-reported outdoor sessions. The user starts and stops a timer; the server keeps time.
 *
 * Policy (also in backend/README.md):
 * - One running session per user. Starting again returns the running session.
 * - Finishing credits min(elapsed, 8 h). Finishing again returns the stored result.
 * - A session left running for more than 12 h is closed as "abandoned" and credits nothing:
 *   we don't guess how long someone really spent outside.
 * - A session counts toward the local calendar day (user's timezone) on which it STARTED, so
 *   a walk from 23:30 to 00:30 belongs to the first day. That date is frozen at start time.
 */
export const MAX_CREDITED_SECONDS = 8 * 3600;
export const ABANDON_AFTER_SECONDS = 12 * 3600;

export function creditedSeconds(startedAt: Date, endedAt: Date): number {
  const elapsed = Math.floor((endedAt.getTime() - startedAt.getTime()) / 1000);
  return Math.max(0, Math.min(MAX_CREDITED_SECONDS, elapsed));
}

export function isAbandoned(startedAt: Date, now: Date): boolean {
  return now.getTime() - startedAt.getTime() > ABANDON_AFTER_SECONDS * 1000;
}

/** Whole minutes for display and goals (seconds are kept for exact sums). */
export function toMinutes(seconds: number): number {
  return Math.floor(Math.max(0, seconds) / 60);
}
