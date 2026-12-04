import { sql, type ExpressionBuilder } from 'kysely';
import type { AppContext } from '../app.js';
import type { DB, Difficulty, QuestCategory, QuestRow } from '../db/types.js';
import { Errors } from '../http/errors.js';

export type DurationFilter = 'under30' | 'under60' | '60to120' | 'halfday';
export type LocationFilter = 'near' | 'any' | 'home';
export type ActivityFilter = 'solo' | 'group' | 'either';

export interface QuestFilters {
  q?: string;
  category?: QuestCategory;
  difficulty?: Difficulty;
  duration?: DurationFilter;
  location?: LocationFilter;
  activity?: ActivityFilter;
  featured?: boolean;
  excludeActive?: boolean;
  page: number;
  pageSize: number;
}

export interface QuestWithStatus {
  quest: QuestRow;
  myStatus: 'active' | null;
}

export interface MyAssignment {
  id: string;
  status: 'active';
  acceptedAt: Date;
  dueAt: Date;
}

/** Escapes LIKE wildcards so user input is matched literally. */
function likePattern(input: string): string {
  return `%${input.replace(/[\\%_]/g, (c) => `\\${c}`)}%`;
}

export class QuestService {
  constructor(private readonly ctx: AppContext) {}

  async list(filters: QuestFilters, userId: string | null): Promise<{ items: QuestWithStatus[]; total: number }> {
    const now = this.ctx.now();
    let base = this.ctx.db.selectFrom('quests').where('quests.is_active', '=', true);

    const q = filters.q?.trim();
    if (q) {
      const pattern = likePattern(q);
      base = base.where((eb) =>
        eb.or([
          eb('quests.title', 'ilike', pattern),
          eb(sql`quests.category::text`, 'ilike', pattern),
          eb('quests.location_label', 'ilike', pattern),
        ]),
      );
    }
    if (filters.category) base = base.where('quests.category', '=', filters.category);
    if (filters.difficulty) base = base.where('quests.difficulty', '=', filters.difficulty);
    switch (filters.duration) {
      case 'under30': base = base.where('quests.duration_minutes', '<=', 30); break;
      case 'under60': base = base.where('quests.duration_minutes', '<=', 60); break;
      case '60to120': base = base.where('quests.duration_minutes', '>=', 60).where('quests.duration_minutes', '<=', 120); break;
      case 'halfday': base = base.where('quests.duration_minutes', '>', 120); break;
      default: break;
    }
    if (filters.location === 'near') base = base.where('quests.is_at_home', '=', false);
    if (filters.location === 'home') base = base.where('quests.is_at_home', '=', true);
    if (filters.activity === 'solo') base = base.where('quests.is_group', '=', false);
    if (filters.activity === 'group') base = base.where('quests.is_group', '=', true);
    if (filters.featured) base = base.where('quests.featured_rank', 'is not', null);

    const activeFor = (eb: ExpressionBuilder<DB, 'quests'>, uid: string) =>
      eb.exists(
        eb
          .selectFrom('user_quests')
          .select(sql`1`.as('one'))
          .whereRef('user_quests.quest_id', '=', 'quests.id')
          .where('user_quests.user_id', '=', uid)
          .where('user_quests.status', '=', 'active')
          .where('user_quests.due_at', '>=', now),
      );
    if (filters.excludeActive && userId) base = base.where((eb) => eb.not(activeFor(eb, userId)));

    const totalRow = await base.select(sql<number>`count(*)::int`.as('n')).executeTakeFirstOrThrow();

    const rows = await base
      .selectAll('quests')
      .select((eb) => (userId ? activeFor(eb, userId).as('is_mine_active') : sql<boolean>`false`.as('is_mine_active')))
      .orderBy(sql`quests.featured_rank asc nulls last`)
      .orderBy('quests.title')
      .orderBy('quests.id')
      .limit(filters.pageSize)
      .offset((filters.page - 1) * filters.pageSize)
      .execute();

    return {
      total: totalRow.n,
      items: rows.map(({ is_mine_active, ...quest }) => ({
        quest: quest as QuestRow,
        myStatus: is_mine_active ? ('active' as const) : null,
      })),
    };
  }

  async detail(questId: string, userId: string | null): Promise<{ quest: QuestRow; steps: string[]; myAssignment: MyAssignment | null }> {
    const quest = await this.ctx.db
      .selectFrom('quests')
      .selectAll()
      .where('id', '=', questId)
      .where('is_active', '=', true)
      .executeTakeFirst();
    if (!quest) throw Errors.notFound('Quest');

    const steps = await this.ctx.db
      .selectFrom('quest_steps')
      .select('body')
      .where('quest_id', '=', questId)
      .orderBy('position')
      .execute();

    let myAssignment: MyAssignment | null = null;
    if (userId) {
      const uq = await this.ctx.db
        .selectFrom('user_quests')
        .select(['id', 'accepted_at', 'due_at'])
        .where('user_id', '=', userId)
        .where('quest_id', '=', questId)
        .where('status', '=', 'active')
        .where('due_at', '>=', this.ctx.now())
        .executeTakeFirst();
      if (uq) myAssignment = { id: uq.id, status: 'active', acceptedAt: uq.accepted_at, dueAt: uq.due_at };
    }
    return { quest, steps: steps.map((s) => s.body), myAssignment };
  }
}
