import { sql } from 'kysely';
import { Type } from 'typebox';
import type { FastifyInstance } from 'fastify';
import type { AppContext } from '../app.js';
import { currentUserId, requireAuth } from '../auth/authenticate.js';
import { presentNotification } from '../http/presenters.js';
import { PageQuery, errorResponses } from '../http/schemas.js';

/** Achievements, notifications and the activity ledger for the signed-in user. */
export function registerMeFeedRoutes(app: FastifyInstance, ctx: AppContext): void {
  const authed = requireAuth(ctx);
  const security = [{ bearerAuth: [] }];

  app.get(
    '/api/v1/me/achievements',
    {
      preHandler: authed,
      schema: {
        tags: ['achievements'],
        summary: 'Badge catalog with your unlock state',
        security,
        response: {
          200: Type.Object({ items: Type.Array(Type.Ref('Achievement')), unlockedCount: Type.Integer(), total: Type.Integer() }),
          ...errorResponses(401),
        },
      },
    },
    async (request) => {
      const userId = currentUserId(request);
      const rows = await ctx.db
        .selectFrom('achievements as a')
        .leftJoin('user_achievements as ua', (join) => join.onRef('ua.achievement_id', '=', 'a.id').on('ua.user_id', '=', userId))
        .select(['a.id', 'a.slug', 'a.name', 'a.description', 'a.icon_key', 'ua.unlocked_at'])
        .orderBy('a.sort_order')
        .execute();
      const items = rows.map((r) => ({
        id: r.id,
        slug: r.slug,
        name: r.name,
        description: r.description,
        iconKey: r.icon_key,
        unlocked: r.unlocked_at !== null,
        unlockedAt: r.unlocked_at ? r.unlocked_at.toISOString() : null,
      }));
      return { items, unlockedCount: items.filter((i) => i.unlocked).length, total: items.length };
    },
  );

  app.get(
    '/api/v1/me/notifications',
    {
      preHandler: authed,
      schema: {
        tags: ['notifications'],
        summary: 'Your notifications, newest first, with unread count',
        security,
        querystring: Type.Object({ ...PageQuery }, { additionalProperties: false }),
        response: {
          200: Type.Object({
            items: Type.Array(Type.Ref('Notification')),
            page: Type.Integer(),
            pageSize: Type.Integer(),
            total: Type.Integer(),
            unreadCount: Type.Integer(),
          }),
          ...errorResponses(400, 401),
        },
      },
    },
    async (request) => {
      const userId = currentUserId(request);
      const { page = 1, pageSize = 20 } = request.query as { page?: number; pageSize?: number };
      const counts = await ctx.db
        .selectFrom('notifications')
        .select([sql<number>`count(*)::int`.as('total'), sql<number>`count(*) filter (where read_at is null)::int`.as('unread')])
        .where('user_id', '=', userId)
        .executeTakeFirstOrThrow();
      const rows = await ctx.db
        .selectFrom('notifications')
        .selectAll()
        .where('user_id', '=', userId)
        .orderBy('created_at', 'desc')
        .orderBy('id', 'desc')
        .limit(pageSize)
        .offset((page - 1) * pageSize)
        .execute();
      return { items: rows.map(presentNotification), page, pageSize, total: counts.total, unreadCount: counts.unread };
    },
  );

  app.patch(
    '/api/v1/me/notifications/read',
    {
      preHandler: authed,
      schema: {
        tags: ['notifications'],
        summary: 'Mark notifications read (all of them when `ids` is omitted)',
        security,
        body: Type.Object(
          { ids: Type.Optional(Type.Array(Type.String({ format: 'uuid' }), { minItems: 1, maxItems: 100 })) },
          { additionalProperties: false },
        ),
        response: { 200: Type.Object({ updated: Type.Integer(), unreadCount: Type.Integer() }), ...errorResponses(400, 401) },
      },
    },
    async (request) => {
      const userId = currentUserId(request);
      const { ids } = (request.body ?? {}) as { ids?: string[] };
      let q = ctx.db.updateTable('notifications').set({ read_at: ctx.now() }).where('user_id', '=', userId).where('read_at', 'is', null);
      if (ids) q = q.where('id', 'in', ids);
      const res = await q.executeTakeFirst();
      const unread = await ctx.db
        .selectFrom('notifications')
        .select(sql<number>`count(*)::int`.as('n'))
        .where('user_id', '=', userId)
        .where('read_at', 'is', null)
        .executeTakeFirstOrThrow();
      return { updated: Number(res.numUpdatedRows), unreadCount: unread.n };
    },
  );

  app.get(
    '/api/v1/me/activity',
    {
      preHandler: authed,
      schema: {
        tags: ['activity'],
        summary: 'Your activity ledger (accepts, completions, expiries, badges, level-ups), newest first',
        security,
        querystring: Type.Object({ ...PageQuery }, { additionalProperties: false }),
        response: {
          200: Type.Object({ items: Type.Array(Type.Ref('Activity')), page: Type.Integer(), pageSize: Type.Integer(), total: Type.Integer() }),
          ...errorResponses(400, 401),
        },
      },
    },
    async (request) => {
      const userId = currentUserId(request);
      const { page = 1, pageSize = 20 } = request.query as { page?: number; pageSize?: number };
      const total = await ctx.db
        .selectFrom('activity_events')
        .select(sql<number>`count(*)::int`.as('n'))
        .where('user_id', '=', userId)
        .executeTakeFirstOrThrow();
      const rows = await ctx.db
        .selectFrom('activity_events as e')
        .leftJoin('quests as q', 'q.id', 'e.quest_id')
        .leftJoin('achievements as a', 'a.id', 'e.achievement_id')
        .select(['e.id', 'e.type', 'e.xp_delta', 'e.created_at', 'e.metadata', 'q.id as quest_id', 'q.title as quest_title', 'a.id as achievement_id', 'a.name as achievement_name'])
        .where('e.user_id', '=', userId)
        .orderBy('e.created_at', 'desc')
        .orderBy('e.id', 'desc')
        .limit(pageSize)
        .offset((page - 1) * pageSize)
        .execute();
      return {
        items: rows.map((r) => ({
          id: r.id,
          type: r.type,
          xpDelta: r.xp_delta,
          createdAt: r.created_at.toISOString(),
          quest: r.quest_id && r.quest_title ? { id: r.quest_id, title: r.quest_title } : null,
          achievement: r.achievement_id && r.achievement_name ? { id: r.achievement_id, name: r.achievement_name } : null,
          level: typeof r.metadata?.level === 'number' ? r.metadata.level : null,
        })),
        page,
        pageSize,
        total: total.n,
      };
    },
  );
}
