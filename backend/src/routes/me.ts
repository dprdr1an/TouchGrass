import { Type } from 'typebox';
import type { FastifyInstance } from 'fastify';
import type { AppContext } from '../app.js';
import { currentUserId, requireAuth } from '../auth/authenticate.js';
import { Errors } from '../http/errors.js';
import { presentProfile } from '../http/presenters.js';
import { errorResponses } from '../http/schemas.js';
import { cleanName, cleanTimeZone, type AuthService } from '../services/auth-service.js';
import { getUserStats } from '../services/stats-service.js';

export function registerMeRoutes(app: FastifyInstance, ctx: AppContext, auth: AuthService): void {
  const authed = requireAuth(ctx);

  const loadProfile = async (userId: string) => {
    const user = await ctx.db.selectFrom('users').selectAll().where('id', '=', userId).executeTakeFirstOrThrow();
    const stats = await getUserStats(ctx.db, user.id, user.timezone, ctx.now());
    return presentProfile(user, stats);
  };

  app.get(
    '/api/v1/me',
    {
      preHandler: authed,
      schema: {
        tags: ['profile'],
        summary: 'Current profile with server-derived XP, level and streak',
        security: [{ bearerAuth: [] }],
        response: { 200: Type.Ref('Profile'), ...errorResponses(401) },
      },
    },
    async (request) => loadProfile(currentUserId(request)),
  );

  app.patch(
    '/api/v1/me',
    {
      preHandler: authed,
      schema: {
        tags: ['profile'],
        summary: 'Update allowed profile fields (firstName, lastName, timezone, weeklyOutdoorGoalMinutes)',
        security: [{ bearerAuth: [] }],
        body: Type.Object(
          {
            firstName: Type.Optional(Type.String({ minLength: 1, maxLength: 50 })),
            lastName: Type.Optional(Type.Union([Type.String({ maxLength: 50 }), Type.Null()])),
            timezone: Type.Optional(Type.String({ minLength: 1, maxLength: 64 })),
            weeklyOutdoorGoalMinutes: Type.Optional(Type.Integer({ minimum: 15, maximum: 2520 })),
          },
          { additionalProperties: false },
        ),
        response: { 200: Type.Ref('Profile'), ...errorResponses(400, 401) },
      },
    },
    async (request) => {
      const userId = currentUserId(request);
      const body = request.body as { firstName?: string; lastName?: string | null; timezone?: string; weeklyOutdoorGoalMinutes?: number };
      const updates: { first_name?: string; last_name?: string | null; timezone?: string; weekly_outdoor_goal_minutes?: number } = {};
      if (body.firstName !== undefined) updates.first_name = cleanName(body.firstName, 'firstName');
      if (body.lastName !== undefined) updates.last_name = body.lastName ? cleanName(body.lastName, 'lastName') : null;
      if (body.timezone !== undefined) updates.timezone = cleanTimeZone(body.timezone);
      if (body.weeklyOutdoorGoalMinutes !== undefined) updates.weekly_outdoor_goal_minutes = body.weeklyOutdoorGoalMinutes;
      if (Object.keys(updates).length === 0) {
        throw Errors.validation('Nothing to update.', [{ message: 'Send at least one of firstName, lastName, timezone, weeklyOutdoorGoalMinutes' }]);
      }
      await ctx.db.updateTable('users').set(updates).where('id', '=', userId).execute();
      return loadProfile(userId);
    },
  );

  app.delete(
    '/api/v1/me',
    {
      preHandler: authed,
      config: { rateLimit: { max: ctx.config.authRateLimitPerMinute, timeWindow: '1 minute' } },
      schema: {
        tags: ['profile'],
        summary: 'Permanently delete the account and all of its data',
        security: [{ bearerAuth: [] }],
        body: Type.Object({ password: Type.String({ minLength: 1, maxLength: 128 }) }, { additionalProperties: false }),
        response: { 204: Type.Null(), ...errorResponses(400, 401, 403, 429) },
      },
    },
    async (request, reply) => {
      const { password } = request.body as { password: string };
      await auth.deleteAccount(currentUserId(request), password);
      return reply.status(204).send();
    },
  );
}
