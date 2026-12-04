import { sql } from 'kysely';
import type { AppContext } from '../app.js';
import { progressValue } from '../domain/achievements.js';
import { toMinutes } from '../domain/outdoor.js';
import { isValidDate, localDate, weekContaining } from '../domain/time.js';
import { Errors } from '../http/errors.js';
import { loadActivity } from './activity-service.js';
import { metricsFor } from './achievement-service.js';
import type { OutdoorService } from './outdoor-service.js';
import { getUserStats } from './stats-service.js';

/**
 * Weekly progress for the Progress screen. Outdoor time comes ONLY from finished,
 * self-reported outdoor sessions. It is never derived from quests, XP or location.
 * Weeks run Monday-Sunday in the user's timezone.
 */
export class WeeklyProgressService {
  constructor(
    private readonly ctx: AppContext,
    private readonly outdoor: OutdoorService,
  ) {}

  async week(userId: string, anchorDate?: string) {
    if (anchorDate !== undefined && !isValidDate(anchorDate)) {
      throw Errors.validation('Some fields are invalid.', [{ field: 'date', message: 'must be a date like 2026-03-02' }]);
    }
    const now = this.ctx.now();
    return this.ctx.db.transaction().execute(async (tx) => {
      const user = await tx
        .selectFrom('users')
        .select(['timezone', 'weekly_outdoor_goal_minutes'])
        .where('id', '=', userId)
        .executeTakeFirstOrThrow();
      await this.outdoor.closeAbandoned(tx, userId, now);

      const today = localDate(now, user.timezone);
      const week = weekContaining(anchorDate ?? today);

      const sessionDays = await tx
        .selectFrom('outdoor_sessions')
        .select(['start_local_date', sql<number>`coalesce(sum(credited_seconds), 0)::int`.as('seconds'), sql<number>`count(*)::int`.as('n')])
        .where('user_id', '=', userId)
        .where('status', '=', 'finished')
        .where('start_local_date', '>=', week.start)
        .where('start_local_date', '<=', week.end)
        .groupBy('start_local_date')
        .execute();
      const questDays = await tx
        .selectFrom('user_quests')
        .select(['completion_local_date', sql<number>`count(*)::int`.as('n')])
        .where('user_id', '=', userId)
        .where('status', '=', 'completed')
        .where('xp_awarded', '>', 0)
        .where('completion_local_date', '>=', week.start)
        .where('completion_local_date', '<=', week.end)
        .groupBy('completion_local_date')
        .execute();

      const secondsByDay = new Map(sessionDays.map((d) => [d.start_local_date, d.seconds]));
      const questsByDay = new Map(questDays.map((d) => [d.completion_local_date!, d.n]));
      const totalSeconds = sessionDays.reduce((sum, d) => sum + d.seconds, 0);
      const totalMinutes = toMinutes(totalSeconds);
      const goal = user.weekly_outdoor_goal_minutes;

      const active = await tx
        .selectFrom('outdoor_sessions')
        .selectAll()
        .where('user_id', '=', userId)
        .where('status', '=', 'active')
        .executeTakeFirst();

      const stats = await getUserStats(tx, userId, user.timezone, now);
      const metrics = await metricsFor(tx, userId, user.timezone, stats);
      const achievements = await tx
        .selectFrom('achievements as a')
        .leftJoin('user_achievements as ua', (join) => join.onRef('ua.achievement_id', '=', 'a.id').on('ua.user_id', '=', userId))
        .select(['a.id', 'a.slug', 'a.name', 'a.description', 'a.icon_key', 'a.criteria_type', 'a.threshold', 'a.criteria_param', 'ua.unlocked_at'])
        .orderBy('a.sort_order')
        .execute();

      const recent = await loadActivity(tx, userId, 10);

      return {
        period: 'week' as const,
        timezone: user.timezone,
        start: week.start,
        end: week.end,
        isCurrentWeek: today >= week.start && today <= week.end,
        outdoor: {
          totalMinutes,
          goalMinutes: goal,
          goalPercent: goal > 0 ? Math.round((totalMinutes / goal) * 100) : 0,
          sessionsCount: sessionDays.reduce((n, d) => n + d.n, 0),
          selfReported: true as const,
          activeSession: active ?? null,
        },
        days: week.days.map((date) => ({
          date,
          outdoorMinutes: toMinutes(secondsByDay.get(date) ?? 0),
          questsCompleted: questsByDay.get(date) ?? 0,
        })),
        achievements: achievements.map((a) => {
          const unlocked = a.unlocked_at !== null;
          const current = progressValue({ criteriaType: a.criteria_type, threshold: a.threshold, criteriaParam: a.criteria_param }, metrics);
          return {
            id: a.id,
            slug: a.slug,
            name: a.name,
            description: a.description,
            iconKey: a.icon_key,
            unlocked,
            unlockedAt: a.unlocked_at ? a.unlocked_at.toISOString() : null,
            progress: { current: Math.min(current, a.threshold), target: a.threshold },
          };
        }),
        recentActivity: recent.items,
      };
    });
  }
}
