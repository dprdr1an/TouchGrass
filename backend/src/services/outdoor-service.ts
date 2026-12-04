import type { AppContext } from '../app.js';
import type { Executor } from '../db/database.js';
import type { OutdoorSessionRow } from '../db/types.js';
import { ABANDON_AFTER_SECONDS, creditedSeconds, toMinutes } from '../domain/outdoor.js';
import { localDate } from '../domain/time.js';
import { Errors } from '../http/errors.js';

export interface SessionResult {
  session: OutdoorSessionRow;
  created?: boolean;
  replayed?: boolean;
}

/** Self-reported outdoor sessions. See src/domain/outdoor.ts for the policy. */
export class OutdoorService {
  constructor(private readonly ctx: AppContext) {}

  /** Closes this user's sessions left running past the abandon limit (credits 0). */
  async closeAbandoned(tx: Executor, userId: string, now: Date): Promise<void> {
    const cutoff = new Date(now.getTime() - ABANDON_AFTER_SECONDS * 1000);
    const stale = await tx
      .selectFrom('outdoor_sessions')
      .select(['id', 'started_at'])
      .where('user_id', '=', userId)
      .where('status', '=', 'active')
      .where('started_at', '<', cutoff)
      .execute();
    for (const s of stale) {
      await tx
        .updateTable('outdoor_sessions')
        .set({
          status: 'abandoned',
          ended_at: new Date(s.started_at.getTime() + ABANDON_AFTER_SECONDS * 1000),
          credited_seconds: 0,
        })
        .where('id', '=', s.id)
        .where('status', '=', 'active')
        .execute();
    }
  }

  async start(userId: string): Promise<SessionResult> {
    const now = this.ctx.now();
    return this.ctx.db.transaction().execute(async (tx) => {
      // Serialises this user's session changes (duplicate taps, retries).
      const user = await tx.selectFrom('users').select(['timezone']).where('id', '=', userId).forUpdate().executeTakeFirstOrThrow();
      await this.closeAbandoned(tx, userId, now);
      const inserted = await tx
        .insertInto('outdoor_sessions')
        .values({ user_id: userId, started_at: now, start_local_date: localDate(now, user.timezone), ended_at: null, credited_seconds: null })
        .onConflict((oc) => oc.column('user_id').where('status', '=', 'active').doNothing())
        .returningAll()
        .executeTakeFirst();
      if (inserted) return { session: inserted, created: true };
      const running = await tx
        .selectFrom('outdoor_sessions')
        .selectAll()
        .where('user_id', '=', userId)
        .where('status', '=', 'active')
        .executeTakeFirstOrThrow();
      return { session: running, created: false };
    });
  }

  async finish(userId: string, sessionId: string): Promise<SessionResult> {
    const now = this.ctx.now();
    const outcome = await this.ctx.db.transaction().execute(async (tx) => {
      await tx.selectFrom('users').select('id').where('id', '=', userId).forUpdate().executeTakeFirstOrThrow();
      await this.closeAbandoned(tx, userId, now);
      const session = await tx
        .selectFrom('outdoor_sessions')
        .selectAll()
        .where('id', '=', sessionId)
        .where('user_id', '=', userId) // another user's id is simply "not found"
        .forUpdate()
        .executeTakeFirst();
      if (!session) return { kind: 'missing' as const };
      if (session.status === 'finished') return { kind: 'done' as const, result: { session, replayed: true } };
      if (session.status === 'abandoned') return { kind: 'abandoned' as const };

      const seconds = creditedSeconds(session.started_at, now);
      const finished = await tx
        .updateTable('outdoor_sessions')
        .set({ status: 'finished', ended_at: now, credited_seconds: seconds })
        .where('id', '=', session.id)
        .where('status', '=', 'active')
        .returningAll()
        .executeTakeFirstOrThrow();
      await tx
        .insertInto('activity_events')
        .values({
          user_id: userId,
          type: 'outdoor_session_finished',
          user_quest_id: null,
          quest_id: null,
          achievement_id: null,
          metadata: JSON.stringify({ minutes: toMinutes(seconds), sessionId: session.id }),
          created_at: now,
        })
        .execute();
      return { kind: 'done' as const, result: { session: finished, replayed: false } };
    });
    if (outcome.kind === 'missing') throw Errors.notFound('Outdoor session');
    if (outcome.kind === 'abandoned') throw Errors.sessionAbandoned();
    return outcome.result;
  }

  async list(userId: string, page: number, pageSize: number) {
    const now = this.ctx.now();
    return this.ctx.db.transaction().execute(async (tx) => {
      await this.closeAbandoned(tx, userId, now);
      const total = await tx
        .selectFrom('outdoor_sessions')
        .select((eb) => eb.fn.countAll<string>().as('n'))
        .where('user_id', '=', userId)
        .executeTakeFirstOrThrow();
      const items = await tx
        .selectFrom('outdoor_sessions')
        .selectAll()
        .where('user_id', '=', userId)
        .orderBy('started_at', 'desc')
        .orderBy('id', 'desc')
        .limit(pageSize)
        .offset((page - 1) * pageSize)
        .execute();
      const active = await tx
        .selectFrom('outdoor_sessions')
        .selectAll()
        .where('user_id', '=', userId)
        .where('status', '=', 'active')
        .executeTakeFirst();
      return { items, total: Number(total.n), active: active ?? null };
    });
  }
}
