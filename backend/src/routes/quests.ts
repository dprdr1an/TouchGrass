import { Type } from 'typebox';
import type { FastifyInstance } from 'fastify';
import type { AppContext } from '../app.js';
import { optionalAuth } from '../auth/authenticate.js';
import { DIFFICULTIES, QUEST_CATEGORIES } from '../db/types.js';
import { presentAssignmentRef, presentQuest } from '../http/presenters.js';
import { PageQuery, errorResponses, paged } from '../http/schemas.js';
import type { QuestFilters, QuestService } from '../services/quest-service.js';

const literalUnion = (values: readonly string[]) => Type.Union(values.map((v) => Type.Literal(v)));

export function registerQuestRoutes(app: FastifyInstance, ctx: AppContext, quests: QuestService): void {
  // The catalog holds no user data, so it is public. A valid bearer token adds `myStatus`.
  app.get(
    '/api/v1/quests',
    {
      preHandler: optionalAuth(ctx),
      schema: {
        tags: ['quests'],
        summary: 'Search and filter the quest catalog',
        description:
          'All filters are optional and combine with AND. `total` is the server-side match count for the filters. ' +
          'duration: under30 (<=30 min), under60 (<=60), 60to120 (60-120), halfday (>120). ' +
          'location: near (not at home), home (at home), any. activity: solo, group, either. ' +
          '`featured=true` limits to the curated list, ordered by rank; `excludeActive=true` (signed-in only) hides quests you already hold.',
        querystring: Type.Object(
          {
            q: Type.Optional(Type.String({ maxLength: 100 })),
            category: Type.Optional(literalUnion(QUEST_CATEGORIES)),
            difficulty: Type.Optional(literalUnion(DIFFICULTIES)),
            duration: Type.Optional(literalUnion(['under30', 'under60', '60to120', 'halfday'])),
            location: Type.Optional(literalUnion(['near', 'any', 'home'])),
            activity: Type.Optional(literalUnion(['solo', 'group', 'either'])),
            featured: Type.Optional(Type.Boolean()),
            excludeActive: Type.Optional(Type.Boolean()),
            ...PageQuery,
          },
          { additionalProperties: false },
        ),
        response: { 200: paged(Type.Ref('Quest')), ...errorResponses(400, 401) },
      },
    },
    async (request) => {
      const query = request.query as Omit<QuestFilters, 'page' | 'pageSize'> & { page?: number; pageSize?: number };
      const filters: QuestFilters = { ...query, page: query.page ?? 1, pageSize: query.pageSize ?? 20 };
      const { items, total } = await quests.list(filters, request.userId);
      return {
        items: items.map((i) => presentQuest(i.quest, i.myStatus)),
        page: filters.page,
        pageSize: filters.pageSize,
        total,
      };
    },
  );

  app.get(
    '/api/v1/quests/:questId',
    {
      preHandler: optionalAuth(ctx),
      schema: {
        tags: ['quests'],
        summary: 'Quest details, steps, and your active assignment (if signed in)',
        params: Type.Object({ questId: Type.String({ format: 'uuid' }) }),
        response: { 200: Type.Ref('QuestDetail'), ...errorResponses(400, 401, 404) },
      },
    },
    async (request) => {
      const { questId } = request.params as { questId: string };
      const d = await quests.detail(questId, request.userId);
      const myStatus = d.myAssignment ? ('active' as const) : null;
      return {
        quest: presentQuest(d.quest, myStatus),
        steps: d.steps,
        myAssignment: d.myAssignment ? presentAssignmentRef(d.myAssignment) : null,
      };
    },
  );
}
