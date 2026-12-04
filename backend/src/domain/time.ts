/**
 * Timezone helpers. Storage is UTC; "days" for streaks and deadlines are calendar days in the
 * user's IANA timezone (users.timezone).
 */

/** Returns the canonical IANA name, or null if the runtime doesn't recognise the zone. */
export function canonicalTimeZone(tz: string): string | null {
  if (!tz || tz.length > 64) return null;
  try {
    return new Intl.DateTimeFormat('en-US', { timeZone: tz }).resolvedOptions().timeZone;
  } catch {
    return null;
  }
}

interface WallClock {
  year: number;
  month: number;
  day: number;
  hour: number;
  minute: number;
  second: number;
}

function wallClock(instant: Date, timeZone: string): WallClock {
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone,
    hourCycle: 'h23',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  }).formatToParts(instant);
  const get = (type: string) => Number(parts.find((p) => p.type === type)?.value ?? 0);
  return {
    year: get('year'),
    month: get('month'),
    day: get('day'),
    hour: get('hour'),
    minute: get('minute'),
    second: get('second'),
  };
}

/** The user's local calendar date as 'YYYY-MM-DD'. */
export function localDate(instant: Date, timeZone: string): string {
  const w = wallClock(instant, timeZone);
  return `${w.year}-${String(w.month).padStart(2, '0')}-${String(w.day).padStart(2, '0')}`;
}

/** The user's local hour of day, 0-23. */
export function localHour(instant: Date, timeZone: string): number {
  return wallClock(instant, timeZone).hour;
}

/** Offset of `timeZone` from UTC at `instant`, in milliseconds (e.g. +8h for Asia/Manila). */
function offsetMs(instant: Date, timeZone: string): number {
  const w = wallClock(instant, timeZone);
  const asUtc = Date.UTC(w.year, w.month - 1, w.day, w.hour, w.minute, w.second);
  return asUtc - Math.floor(instant.getTime() / 1000) * 1000;
}

/** Adds whole days to a 'YYYY-MM-DD' string. */
export function addDays(date: string, days: number): string {
  const [y, m, d] = date.split('-').map(Number) as [number, number, number];
  const t = new Date(Date.UTC(y, m - 1, d + days));
  return t.toISOString().slice(0, 10);
}

/** The UTC instant at which local midnight starts `date` ('YYYY-MM-DD') in `timeZone`. DST-safe. */
export function startOfLocalDay(date: string, timeZone: string): Date {
  const [y, m, d] = date.split('-').map(Number) as [number, number, number];
  const guess = Date.UTC(y, m - 1, d, 0, 0, 0);
  let instant = guess - offsetMs(new Date(guess), timeZone);
  // Re-check once: the offset at the guessed instant can differ across a DST change.
  instant = guess - offsetMs(new Date(instant), timeZone);
  return new Date(instant);
}

/** One minute before the next local midnight: the default "by end of today" deadline. */
export function endOfLocalDay(instant: Date, timeZone: string): Date {
  const tomorrow = addDays(localDate(instant, timeZone), 1);
  return new Date(startOfLocalDay(tomorrow, timeZone).getTime() - 60_000);
}

/** ISO weekday of a 'YYYY-MM-DD' date: 1 = Monday ... 7 = Sunday. */
export function isoWeekday(date: string): number {
  const [y, m, d] = date.split('-').map(Number) as [number, number, number];
  const day = new Date(Date.UTC(y, m - 1, d)).getUTCDay();
  return day === 0 ? 7 : day;
}

/** Monday..Sunday local week containing `date` ('YYYY-MM-DD'). */
export function weekContaining(date: string): { start: string; end: string; days: string[] } {
  const start = addDays(date, 1 - isoWeekday(date));
  const days = Array.from({ length: 7 }, (_, i) => addDays(start, i));
  return { start, end: days[6]!, days };
}

/** True for a real calendar date in 'YYYY-MM-DD' form. */
export function isValidDate(date: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return false;
  const [y, m, d] = date.split('-').map(Number) as [number, number, number];
  const t = new Date(Date.UTC(y, m - 1, d));
  return t.getUTCFullYear() === y && t.getUTCMonth() === m - 1 && t.getUTCDate() === d;
}
