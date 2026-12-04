import type { AppContext } from '../app.js';
import type { Executor } from '../db/database.js';
import type { QuestRow, UserQuestRow, UserQuestStatus } from '../db/types.js';
import { endOfLocalDay, localDate } from '../domain/time.js';
import { Errors } from '../http/errors.js';
import { unlockAchievements, type UnlockedAchievement } from './achievement-service.js';
import { getUserStats, type UserStats } from './stats-service.js';

export interface UserQuestWithQuest {
  userQuest: UserQuestRow;
  quest: QuestRow;
}

export interface CheckInResult {
  userQuest: UserQuestRow;
  quest: QuestRow;
  replayed: boolean;
  xpAwarded: number;
  leveledUp: boolean;
  unlockedAchievements: UnlockedAchievement[];
  stats: UserStats;
}

const EXPIRE_ORDER: Record<UserQuestStatus, 'due_at' | 'completed_at' | 'expired_at'> = {
  active: 'due_at',
  completed: 'completed_at',
  expired: 'expired_at',
};

/**
 * Quest assignment lifecycle: active -> completed, or active -> expired. Nothing else.
 * The server decides deadlines, XP, streaks and unlocks; the client only names which
 * assignment it is checking in.
 */
export class QuestLifecycleService {
  constructor(private readonly ctx: AppContext) {}

  /**
   * Moves this user's overdue active assignments to `expired` (with ledger event and
   * notification). Runs lazily before reads/mutations of the user's quests, so there is no
   * background job.
   */
  async expireOverdue(tx: Executor, userId: string, now: Date): Promise<number> {
    const expired = await tx
      .updateTable('user_quests')
      .set({ status: 'expired', expired_at: now })
      .where('user_id', '=', userId)
      .where('status', '=', 'active')
      .where('due_at', '<', now)
      .returning(['id', 'quest_id'])
      .execute();
    for (const uq of expired) {
      const quest = await tx.selectFrom('quests').select('title').where('id', '=', uq.quest_id).executeTakeFirstOrThrow();
      await tx
        .insertInto('activity_events')
        .values({ user_id: userId, type: 'quest_expired', user_quest_id: uq.id, quest_id: uq.quest_id, achievement_id: null, metadata: null, created_at: now })
        .execute();
      await tx
        .insertInto('notifications')
        .values({
          user_id: userId,
          type: 'quest_expired',
          title: 'Quest expired',
          body: `${quest.title} ran out of time. You can accept it again whenever you like.`,
          target_type: 'quest',
          target_id: uq.quest_id,
          created_at: now,
        })
        .execute();
    }
    return expired.length;
  }

  async list(
    userId: string,
    status: UserQuestStatus,
    page: number,
    pageSize: number,
  ): Promise<{ items: UserQuestWithQuest[]; total: number; counts: Record<UserQuestStatus, number> }> {
    const now = this.ctx.now();
    return this.ctx.db.transaction().execute(async (tx) => {
      await this.expireOverdue(tx, userId, now);

      const countRows = await tx
        .selectFrom('user_quests')
        .select(['status', (eb) => eb.fn.countAll<string>().as('n')])
        .where('user_id', '=', userId)
        .groupBy('status')
        .execute();
      const counts: Record<UserQuestStatus, number> = { active: 0, completed: 0, expired: 0 };
      for (const r of countRows) counts[r.status] = Number(r.n);

      const orderColumn = EXPIRE_ORDER[status];
      const rows = await tx
        .selectFrom('user_quests as uq')
        .innerJoin('quests as q', 'q.id', 'uq.quest_id')
        .selectAll('uq')
        .select([
          'q.id as q_id', 'q.slug as q_slug', 'q.title as q_title', 'q.description as q_description',
          'q.category as q_category', 'q.difficulty as q_difficulty', 'q.xp_reward as q_xp_reward',
          'q.duration_minutes as q_duration_minutes', 'q.distance_label as q_distance_label',
          'q.location_label as q_location_label', 'q.is_at_home as q_is_at_home', 'q.is_group as q_is_group',
          'q.availability_label as q_availability_label', 'q.completion_window_hours as q_completion_window_hours',
          'q.tip as q_tip', 'q.image_key as q_image_key', 'q.is_active as q_is_active',
          'q.featured_rank as q_featured_rank', 'q.created_at as q_created_at', 'q.updated_at as q_updated_at',
        ])
        .where('uq.user_id', '=', userId)
        .where('uq.status', '=', status)
        .orderBy(`uq.${orderColumn}`, status === 'active' ? 'asc' : 'desc')
        .orderBy('uq.id')
        .limit(pageSize)
        .offset((page - 1) * pageSize)
        .execute();

      return {
        counts,
        total: counts[status],
        items: rows.map((r) => {
          const quest: QuestRow = {
            id: r.q_id, slug: r.q_slug, title: r.q_title, description: r.q_description, category: r.q_category,
            difficulty: r.q_difficulty, xp_reward: r.q_xp_reward, duration_minutes: r.q_duration_minutes,
            distance_label: r.q_distance_label, location_label: r.q_location_label, is_at_home: r.q_is_at_home,
            is_group: r.q_is_group, availability_label: r.q_availability_label,
            completion_window_hours: r.q_completion_window_hours, tip: r.q_tip, image_key: r.q_image_key,
            is_active: r.q_is_active, featured_rank: r.q_featured_rank, created_at: r.q_created_at, updated_at: r.q_updated_at,
          };
          const userQuest: UserQuestRow = {
            id: r.id, user_id: r.user_id, quest_id: r.quest_id, status: r.status, accepted_at: r.accepted_at,
            due_at: r.due_at, completed_at: r.completed_at, expired_at: r.expired_at, xp_awarded: r.xp_awarded,
            minutes_credited: r.minutes_credited, completion_local_date: r.completion_local_date,
            created_at: r.created_at, updated_at: r.updated_at,
          };
          return { userQuest, quest };
        }),
      };
    });
  }

  /**
   * Accepts a quest. Idempotent: if the user already holds an active assignment for it, that
   * one is returned (`created: false`). Re-accepting after completion or expiry creates a new one.
   */
  async accept(userId: string, questId: string): Promise<{ created: boolean } & UserQuestWithQuest> {
    const now = this.ctx.now();
    return this.ctx.db.transaction().execute(async (tx) => {
      const user = await tx.selectFrom('users').select(['timezone']).where('id', '=', userId).forUpdate().executeTakeFirstOrThrow();
      const quest = await tx.selectFrom('quests').selectAll().where('id', '=', questId).executeTakeFirst();
      if (!quest) throw Errors.notFound('Quest');
      if (!quest.is_active) throw Errors.questUnavailable();

      await this.expireOverdue(tx, userId, now);

      let dueAt = quest.completion_window_hours
        ? new Date(now.getTime() + quest.completion_window_hours * 3_600_000)
        : endOfLocalDay(now, user.timezone);
      // Accepted in the last minute of the day: give the user until the end of tomorrow.
      if (dueAt.getTime() <= now.getTime()) dueAt = endOfLocalDay(new Date(now.getTime() + 86_400_000), user.timezone);

      const inserted = await tx
        .insertInto('user_quests')
        .values({ user_id: userId, quest_id: questId, accepted_at: now, due_at: dueAt, xp_awarded: null, minutes_credited: null, completion_local_date: null })
        .onConflict((oc) => oc.columns(['user_id', 'quest_id']).where('status', '=', 'active').doNothing())
        .returningAll()
        .executeTakeFirst();

      if (inserted) {
        await tx
          .insertInto('activity_events')
          .values({ user_id: userId, type: 'quest_accepted', user_quest_id: inserted.id, quest_id: questId, achievement_id: null, metadata: null, created_at: now })
          .execute();
        return { created: true, userQuest: inserted, quest };
      }
      const existing = await tx
        .selectFrom('user_quests')
        .selectAll()
        .where('user_id', '=', userId)
        .where('quest_id', '=', questId)
        .where('status', '=', 'active')
        .executeTakeFirstOrThrow();
      return { created: false, userQuest: existing, quest };
    });
  }

  /**
   * Completes an active assignment in one transaction:
   * 1. award XP (server value; once per quest per local day);
   * 2. record the local date for streaks;
   * 3. append ledger events;
   * 4. unlock achievements;
   * 5. notify.
   * Replaying a completed check-in returns the stored outcome and awards nothing.
   */
  async checkIn(userId: string, userQuestId: string): Promise<CheckInResult> {
    const now = this.ctx.now();
    const outcome = await this.ctx.db.transaction().execute(async (tx) => {
      // Locking the user row serialises every check-in for this user, so "XP once per day",
      // level-up detection and achievement unlocks can't race each other.
      const user = await tx.selectFrom('users').select(['id', 'timezone']).where('id', '=', userId).forUpdate().executeTakeFirstOrThrow();
      const uq = await tx
        .selectFrom('user_quests')
        .selectAll()
        .where('id', '=', userQuestId)
        .where('user_id', '=', userId) // scoped: another user's id is simply "not found"
        .forUpdate()
        .executeTakeFirst();
      if (!uq) throw Errors.notFound('Quest assignment');
      const quest = await tx.selectFrom('quests').selectAll().where('id', '=', uq.quest_id).executeTakeFirstOrThrow();

      if (uq.status === 'completed') {
        const stats = await getUserStats(tx, userId, user.timezone, now);
        return { kind: 'done' as const, result: { userQuest: uq, quest, replayed: true, xpAwarded: uq.xp_awarded ?? 0, leveledUp: false, unlockedAchievements: [], stats } };
      }
      if (uq.status === 'expired') return { kind: 'expired' as const };
      if (uq.due_at.getTime() < now.getTime()) {
        await this.expireOverdue(tx, userId, now); // commit the expiry, then report it
        return { kind: 'expired' as const };
      }

      const today = localDate(now, user.timezone);
      const alreadyRewardedToday = await tx
        .selectFrom('user_quests')
        .select('id')
        .where('user_id', '=', userId)
        .where('quest_id', '=', uq.quest_id)
        .where('status', '=', 'completed')
        .where('completion_local_date', '=', today)
        .where('xp_awarded', '>', 0)
        .executeTakeFirst();
      const xp = alreadyRewardedToday ? 0 : quest.xp_reward;
      const minutes = alreadyRewardedToday ? 0 : quest.duration_minutes;

      const before = await getUserStats(tx, userId, user.timezone, now);

      const completed = await tx
        .updateTable('user_quests')
        .set({ status: 'completed', completed_at: now, xp_awarded: xp, minutes_credited: minutes, completion_local_date: today })
        .where('id', '=', uq.id)
        .where('status', '=', 'active')
        .returningAll()
        .executeTakeFirstOrThrow();

      await tx
        .insertInto('activity_events')
        .values({ user_id: userId, type: 'quest_completed', user_quest_id: uq.id, quest_id: quest.id, achievement_id: null, xp_delta: xp, metadata: null, created_at: now })
        .execute();
      await tx
        .insertInto('notifications')
        .values({
          user_id: userId,
          type: 'quest_completed',
          title: 'Quest complete',
          body: xp > 0
            ? `You earned ${xp} XP for ${quest.title}.`
            : `${quest.title} is logged. XP for a quest is awarded once per day.`,
          target_type: 'user_quest',
          target_id: uq.id,
          created_at: now,
        })
        .execute();

      let stats = await getUserStats(tx, userId, user.timezone, now);
      const leveledUp = stats.level > before.level;
      if (leveledUp) {
        await tx
          .insertInto('activity_events')
          .values({ user_id: userId, type: 'level_up', user_quest_id: uq.id, quest_id: null, achievement_id: null, metadata: JSON.stringify({ level: stats.level }), created_at: now })
          .execute();
        await tx
          .insertInto('notifications')
          .values({ user_id: userId, type: 'level_up', title: `Level ${stats.level}!`, body: `You're now a Level ${stats.level} ${stats.levelTitle}. Keep it up.`, target_type: null, target_id: null, created_at: now })
          .execute();
      }

      const unlockedAchievements = await unlockAchievements(tx, userId, user.timezone, stats, now);
      if (unlockedAchievements.length > 0) stats = await getUserStats(tx, userId, user.timezone, now);

      return { kind: 'done' as const, result: { userQuest: completed, quest, replayed: false, xpAwarded: xp, leveledUp, unlockedAchievements, stats } };
    });

    if (outcome.kind === 'expired') throw Errors.questExpired();
    return outcome.result;
  }
}
