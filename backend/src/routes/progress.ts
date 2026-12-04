import { Type } from 'typebox';
import type { FastifyInstance } from 'fastify';
import type { AppContext } from '../app.js';
import { currentUserId, requireAuth } from '../auth/authenticate.js';
import { presentSession } from '../http/presenters.js';
import { PageQuery, errorResponses } from '../http/schemas.js';
import type { OutdoorService } from '../services/outdoor-service.js';
import type { WeeklyProgressService } from '../services/weekly-progress-service.js';

export function registerProgressRoutes(
  app: FastifyInstance,
  ctx: AppContext,
  outdoor: OutdoorService,
  progress: WeeklyProgressService,
): void {
  const authed = requireAuth(ctx);
  const security = [{ bearerAuth: [] }];

  app.get(
    '/api/v1/me/progress',
    {
      preHandler: authed,
      schema: {
        tags: ['progress'],
        summary: 'Weekly progress: self-reported outdoor time vs goal, daily buckets, badge progress, recent activity',
        description:
          'Weeks run Monday-Sunday in your timezone. `date` (any day, YYYY-MM-DD) selects a past or future week; default is the current week. ' +
          'Outdoor minutes come only from finished self-reported outdoor sessions, counted on the local day each session started.',
        security,
        querystring: Type.Object(
          { period: Type.Optional(Type.Literal('week')), date: Type.Optional(Type.String({ maxLength: 10 })) },
          { additionalProperties: false },
        ),
        response: { 200: Type.Ref('WeeklyProgress'), ...errorResponses(400, 401) },
      },
    },
    async (request) => {
      const { date } = request.query as { date?: string };
      const r = await progress.week(currentUserId(request), date);
      return { ...r, outdoor: { ...r.outdoor, activeSession: r.outdoor.activeSession ? presentSession(r.outdoor.activeSession) : null } };
    },
  );

  app.post(
    '/api/v1/me/outdoor-sessions',
    {
      preHandler: authed,
      schema: {
        tags: ['progress'],
        summary: 'Start a self-reported outdoor session (idempotent while one is running)',
        description:
          '201 starts a session. 200 returns the session that is already running. The server records the start time. ' +
          'Send `{}` as a JSON body.',
        security,
        body: Type.Ref('EmptyRequest'),
        response: { 200: Type.Ref('OutdoorSession'), 201: Type.Ref('OutdoorSession'), ...errorResponses(400, 401, 415) },
      },
    },
    async (request, reply) => {
      const r = await outdoor.start(currentUserId(request));
      return reply.status(r.created ? 201 : 200).send(presentSession(r.session));
    },
  );

  app.post(
    '/api/v1/me/outdoor-sessions/:sessionId/finish',
    {
      preHandler: authed,
      schema: {
        tags: ['progress'],
        summary: 'Stop a running session and credit its duration (idempotent)',
        description:
          'Credits min(elapsed, 8 hours). Calling it again returns the finished session unchanged. ' +
          '409 SESSION_ABANDONED if the session ran more than 12 hours without being stopped (it is closed with 0 minutes). ' +
          "Another user's session id returns 404. Send `{}` as a JSON body.",
        security,
        params: Type.Object({ sessionId: Type.String({ format: 'uuid' }) }),
        body: Type.Ref('EmptyRequest'),
        response: { 200: Type.Ref('OutdoorSession'), ...errorResponses(400, 401, 404, 409, 415) },
      },
    },
    async (request) => {
      const { sessionId } = request.params as { sessionId: string };
      return presentSession((await outdoor.finish(currentUserId(request), sessionId)).session);
    },
  );

  app.get(
    '/api/v1/me/outdoor-sessions',
    {
      preHandler: authed,
      schema: {
        tags: ['progress'],
        summary: 'Your outdoor sessions, newest first, plus the running one (if any)',
        security,
        querystring: Type.Object({ ...PageQuery }, { additionalProperties: false }),
        response: {
          200: Type.Object({
            items: Type.Array(Type.Ref('OutdoorSession')),
            page: Type.Integer(),
            pageSize: Type.Integer(),
            total: Type.Integer(),
            active: Type.Union([Type.Ref('OutdoorSession'), Type.Null()]),
          }),
          ...errorResponses(400, 401),
        },
      },
    },
    async (request) => {
      const { page = 1, pageSize = 20 } = request.query as { page?: number; pageSize?: number };
      const r = await outdoor.list(currentUserId(request), page, pageSize);
      return { items: r.items.map(presentSession), page, pageSize, total: r.total, active: r.active ? presentSession(r.active) : null };
    },
  );
}
