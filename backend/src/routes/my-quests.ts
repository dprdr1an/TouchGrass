import { Type } from 'typebox';
import type { FastifyInstance } from 'fastify';
import type { AppContext } from '../app.js';
import { currentUserId, requireAuth } from '../auth/authenticate.js';
import type { UserQuestStatus } from '../db/types.js';
import { presentCheckIn, presentUserQuest } from '../http/presenters.js';
import { PageQuery, errorResponses } from '../http/schemas.js';
import type { QuestLifecycleService } from '../services/quest-lifecycle-service.js';

export function registerMyQuestRoutes(app: FastifyInstance, ctx: AppContext, progress: QuestLifecycleService): void {
  const authed = requireAuth(ctx);
  const security = [{ bearerAuth: [] }];

  app.get(
    '/api/v1/me/quests',
    {
      preHandler: authed,
      schema: {
        tags: ['my quests'],
        summary: 'Your quests by status (overdue active quests are expired first)',
        description: 'Ordering: active by due date (soonest first); completed and expired newest first. `counts` covers all three tabs.',
        security,
        querystring: Type.Object(
          { status: Type.Union([Type.Literal('active'), Type.Literal('completed'), Type.Literal('expired')]), ...PageQuery },
          { additionalProperties: false },
        ),
        response: {
          200: Type.Object({
            items: Type.Array(Type.Ref('UserQuest')),
            page: Type.Integer(),
            pageSize: Type.Integer(),
            total: Type.Integer(),
            counts: Type.Object({ active: Type.Integer(), completed: Type.Integer(), expired: Type.Integer() }),
          }),
          ...errorResponses(400, 401),
        },
      },
    },
    async (request) => {
      const { status, page = 1, pageSize = 20 } = request.query as { status: UserQuestStatus; page?: number; pageSize?: number };
      const r = await progress.list(currentUserId(request), status, page, pageSize);
      return { items: r.items.map((i) => presentUserQuest(i.userQuest, i.quest)), page, pageSize, total: r.total, counts: r.counts };
    },
  );

  app.post(
    '/api/v1/me/quests',
    {
      preHandler: authed,
      schema: {
        tags: ['my quests'],
        summary: 'Accept a quest (idempotent while active)',
        description:
          '201 creates an assignment. 200 returns your existing active assignment for this quest. ' +
          'Deadline: the quest\'s completion window, or 23:59 in your timezone today.',
        security,
        body: Type.Object({ questId: Type.String({ format: 'uuid' }) }, { additionalProperties: false }),
        response: { 200: Type.Ref('UserQuest'), 201: Type.Ref('UserQuest'), ...errorResponses(400, 401, 404, 409) },
      },
    },
    async (request, reply) => {
      const { questId } = request.body as { questId: string };
      const r = await progress.accept(currentUserId(request), questId);
      return reply.status(r.created ? 201 : 200).send(presentUserQuest(r.userQuest, r.quest));
    },
  );

  app.post(
    '/api/v1/me/quests/:userQuestId/check-in',
    {
      preHandler: authed,
      schema: {
        tags: ['my quests'],
        summary: 'Complete an active quest; XP, streak, badges and notifications update atomically',
        description:
          'Safe to retry: a repeated call returns the original outcome with `replayed: true` and awards nothing. ' +
          'XP for the same quest is awarded at most once per local day; later same-day completions earn 0 XP. ' +
          "409 QUEST_EXPIRED if the deadline passed. Another user's assignment id returns 404. " +
          'Send `{}` as a JSON body (Content-Type: application/json); check-in takes no input and stays honor-based.',
        security,
        params: Type.Object({ userQuestId: Type.String({ format: 'uuid' }) }),
        body: Type.Ref('EmptyRequest'),
        response: { 200: Type.Ref('CheckInResult'), ...errorResponses(400, 401, 404, 409, 415) },
      },
    },
    async (request) => {
      const { userQuestId } = request.params as { userQuestId: string };
      return presentCheckIn(await progress.checkIn(currentUserId(request), userQuestId));
    },
  );
}
