import { sql } from 'kysely';
import type { AppContext } from '../app.js';
import type { Executor } from '../db/database.js';
import type { ChallengeMembershipRow, ChallengeRow } from '../db/types.js';
import { challengeStatus, progressWindow, type ChallengeStatus } from '../domain/challenges.js';
import { toMinutes } from '../domain/outdoor.js';
import { Errors } from '../http/errors.js';

export interface ChallengeProgress {
  current: number;
  target: number;
  percent: number;
  completed: boolean;
}

export interface ChallengeView {
  challenge: ChallengeRow;
  status: ChallengeStatus;
  participantsCount: number;
  membership: ChallengeMembershipRow | null;
  progress: ChallengeProgress | null;
}

/**
 * Community challenges. Participant counts come from membership rows. Progress is derived
 * from the user's own authoritative records (completed quests, XP ledger, finished outdoor
 * sessions). Nothing is accepted from the client.
 */
export class ChallengeService {
  constructor(private readonly ctx: AppContext) {}

  async list(status: ChallengeStatus, userId: string | null): Promise<ChallengeView[]> {
    const now = this.ctx.now();
    let q = this.ctx.db.selectFrom('challenges').selectAll().where('is_active', '=', true);
    if (status === 'active') q = q.where('starts_at', '<=', now).where('ends_at', '>', now);
    if (status === 'upcoming') q = q.where('starts_at', '>', now);
    if (status === 'ended') q = q.where('ends_at', '<=', now);
    const rows = await q.orderBy(status === 'ended' ? 'ends_at' : 'ends_at', status === 'ended' ? 'desc' : 'asc').orderBy('title').execute();
    return Promise.all(rows.map((c) => this.view(this.ctx.db, c, userId, now)));
  }

  /** The user's current memberships (not left), soonest-ending first, including ended ones. */
  async mine(userId: string): Promise<ChallengeView[]> {
    const now = this.ctx.now();
    const rows = await this.ctx.db
      .selectFrom('challenges as c')
      .innerJoin('challenge_memberships as m', 'm.challenge_id', 'c.id')
      .selectAll('c')
      .where('m.user_id', '=', userId)
      .where('m.left_at', 'is', null)
      .orderBy(sql`c.ends_at <= ${now}`)
      .orderBy('c.ends_at', 'asc')
      .execute();
    return Promise.all(rows.map((c) => this.view(this.ctx.db, c as ChallengeRow, userId, now)));
  }

  async detail(challengeId: string, userId: string | null): Promise<ChallengeView> {
    const c = await this.ctx.db.selectFrom('challenges').selectAll().where('id', '=', challengeId).where('is_active', '=', true).executeTakeFirst();
    if (!c) throw Errors.notFound('Challenge');
    return this.view(this.ctx.db, c, userId, this.ctx.now());
  }

  /** Idempotent: joining again returns the existing membership (created: false). */
  async join(userId: string, challengeId: string): Promise<{ created: boolean; view: ChallengeView }> {
    const now = this.ctx.now();
    return this.ctx.db.transaction().execute(async (tx) => {
      const c = await tx.selectFrom('challenges').selectAll().where('id', '=', challengeId).executeTakeFirst();
      if (!c) throw Errors.notFound('Challenge');
      if (!c.is_active) throw Errors.challengeUnavailable();
      if (challengeStatus(c.starts_at, c.ends_at, now) === 'ended') {
        // A retry from an existing member still succeeds; newcomers can't join a finished challenge.
        const member = await tx
          .selectFrom('challenge_memberships')
          .select('user_id')
          .where('challenge_id', '=', challengeId)
          .where('user_id', '=', userId)
          .where('left_at', 'is', null)
          .executeTakeFirst();
        if (!member) throw Errors.challengeEnded();
        return { created: false, view: await this.view(tx, c, userId, now) };
      }

      // New member, or a rejoin after leaving: (re)activate the single membership row.
      const changed = await tx
        .insertInto('challenge_memberships')
        .values({ challenge_id: challengeId, user_id: userId, joined_at: now, left_at: null })
        .onConflict((oc) =>
          oc.columns(['challenge_id', 'user_id']).doUpdateSet({ left_at: null }).where('challenge_memberships.left_at', 'is not', null),
        )
        .returning('joined_at')
        .executeTakeFirst();

      if (changed) {
        await tx
          .insertInto('activity_events')
          .values({ user_id: userId, type: 'challenge_joined', challenge_id: challengeId, user_quest_id: null, quest_id: null, achievement_id: null, metadata: null, created_at: now })
          .execute();
      }
      return { created: Boolean(changed), view: await this.view(tx, c, userId, now) };
    });
  }

  /** Idempotent: leaving when not a member succeeds. Ended challenges are frozen. */
  async leave(userId: string, challengeId: string): Promise<void> {
    const now = this.ctx.now();
    const c = await this.ctx.db.selectFrom('challenges').select(['starts_at', 'ends_at']).where('id', '=', challengeId).executeTakeFirst();
    if (!c) throw Errors.notFound('Challenge');
    if (challengeStatus(c.starts_at, c.ends_at, now) === 'ended') throw Errors.challengeEnded();
    await this.ctx.db
      .updateTable('challenge_memberships')
      .set({ left_at: now })
      .where('challenge_id', '=', challengeId)
      .where('user_id', '=', userId)
      .where('left_at', 'is', null)
      .execute();
  }

  private async view(db: Executor, c: ChallengeRow, userId: string | null, now: Date): Promise<ChallengeView> {
    const count = await db
      .selectFrom('challenge_memberships')
      .select(sql<number>`count(*)::int`.as('n'))
      .where('challenge_id', '=', c.id)
      .where('left_at', 'is', null)
      .executeTakeFirstOrThrow();

    let membership: ChallengeMembershipRow | null = null;
    let progress: ChallengeProgress | null = null;
    if (userId) {
      membership =
        (await db
          .selectFrom('challenge_memberships')
          .selectAll()
          .where('challenge_id', '=', c.id)
          .where('user_id', '=', userId)
          .where('left_at', 'is', null)
          .executeTakeFirst()) ?? null;
      if (membership) progress = await this.progress(db, c, userId, membership.joined_at, now);
    }
    return { challenge: c, status: challengeStatus(c.starts_at, c.ends_at, now), participantsCount: count.n, membership, progress };
  }

  async progress(db: Executor, c: ChallengeRow, userId: string, joinedAt: Date, now: Date): Promise<ChallengeProgress> {
    const window = progressWindow(joinedAt, c.starts_at, c.ends_at, now);
    let current = 0;
    if (window) {
      if (c.metric === 'quests_completed') {
        let q = db
          .selectFrom('user_quests as uq')
          .innerJoin('quests as q', 'q.id', 'uq.quest_id')
          .select(sql<number>`count(*)::int`.as('n'))
          .where('uq.user_id', '=', userId)
          .where('uq.status', '=', 'completed')
          .where('uq.xp_awarded', '>', 0)
          .where('uq.completed_at', '>=', window.from)
          .where('uq.completed_at', '<=', window.to);
        if (c.metric_param) q = q.where(sql`q.category::text`, '=', c.metric_param);
        current = (await q.executeTakeFirstOrThrow()).n;
      } else if (c.metric === 'xp_earned') {
        current = (
          await db
            .selectFrom('activity_events')
            .select(sql<number>`coalesce(sum(xp_delta), 0)::int`.as('n'))
            .where('user_id', '=', userId)
            .where('created_at', '>=', window.from)
            .where('created_at', '<=', window.to)
            .executeTakeFirstOrThrow()
        ).n;
      } else {
        const seconds = (
          await db
            .selectFrom('outdoor_sessions')
            .select(sql<number>`coalesce(sum(credited_seconds), 0)::int`.as('n'))
            .where('user_id', '=', userId)
            .where('status', '=', 'finished')
            .where('started_at', '>=', window.from)
            .where('started_at', '<=', window.to)
            .executeTakeFirstOrThrow()
        ).n;
        current = toMinutes(seconds);
      }
    }
    return {
      current,
      target: c.target,
      percent: Math.min(100, Math.floor((current / c.target) * 100)),
      completed: current >= c.target,
    };
  }
}
