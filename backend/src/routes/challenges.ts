import { Type } from 'typebox';
import type { FastifyInstance } from 'fastify';
import type { AppContext } from '../app.js';
import { currentUserId, optionalAuth, requireAuth } from '../auth/authenticate.js';
import type { ChallengeStatus } from '../domain/challenges.js';
import { presentChallenge } from '../http/presenters.js';
import { errorResponses } from '../http/schemas.js';
import type { ChallengeService } from '../services/challenge-service.js';

export function registerChallengeRoutes(app: FastifyInstance, ctx: AppContext, challenges: ChallengeService): void {
  const security = [{ bearerAuth: [] }];
  const ChallengeId = Type.Object({ challengeId: Type.String({ format: 'uuid' }) });

  // Challenge definitions and member counts aren't personal data, so discovery is public.
  // With a valid token each challenge also carries your membership and progress.
  app.get(
    '/api/v1/challenges',
    {
      preHandler: optionalAuth(ctx),
      schema: {
        tags: ['challenges'],
        summary: 'Discover challenges (default: active)',
        description: 'active: started and not ended. upcoming: not started yet (you can already join). ended: finished.',
        querystring: Type.Object(
          { status: Type.Optional(Type.Union([Type.Literal('active'), Type.Literal('upcoming'), Type.Literal('ended')])) },
          { additionalProperties: false },
        ),
        response: { 200: Type.Object({ items: Type.Array(Type.Ref('Challenge')) }), ...errorResponses(400, 401) },
      },
    },
    async (request) => {
      const { status = 'active' } = request.query as { status?: ChallengeStatus };
      return { items: (await challenges.list(status, request.userId)).map(presentChallenge) };
    },
  );

  app.get(
    '/api/v1/challenges/:challengeId',
    {
      preHandler: optionalAuth(ctx),
      schema: {
        tags: ['challenges'],
        summary: 'Challenge details (plus your membership and progress when signed in)',
        params: ChallengeId,
        response: { 200: Type.Ref('Challenge'), ...errorResponses(400, 401, 404) },
      },
    },
    async (request) => {
      const { challengeId } = request.params as { challengeId: string };
      return presentChallenge(await challenges.detail(challengeId, request.userId));
    },
  );

  app.get(
    '/api/v1/me/challenges',
    {
      preHandler: requireAuth(ctx),
      schema: {
        tags: ['challenges'],
        summary: 'Challenges you have joined (running first, then ended), with your progress',
        security,
        response: { 200: Type.Object({ items: Type.Array(Type.Ref('Challenge')) }), ...errorResponses(401) },
      },
    },
    async (request) => ({ items: (await challenges.mine(currentUserId(request))).map(presentChallenge) }),
  );

  app.post(
    '/api/v1/challenges/:challengeId/join',
    {
      preHandler: requireAuth(ctx),
      schema: {
        tags: ['challenges'],
        summary: 'Join a challenge (idempotent)',
        description:
          '201 joins (or rejoins after leaving; your original join time is kept). 200 if you are already a member. ' +
          '409 CHALLENGE_ENDED after the end time. Send `{}` as a JSON body.',
        security,
        params: ChallengeId,
        body: Type.Ref('EmptyRequest'),
        response: { 200: Type.Ref('Challenge'), 201: Type.Ref('Challenge'), ...errorResponses(400, 401, 404, 409, 415) },
      },
    },
    async (request, reply) => {
      const { challengeId } = request.params as { challengeId: string };
      const r = await challenges.join(currentUserId(request), challengeId);
      return reply.status(r.created ? 201 : 200).send(presentChallenge(r.view));
    },
  );

  app.delete(
    '/api/v1/challenges/:challengeId/join',
    {
      preHandler: requireAuth(ctx),
      schema: {
        tags: ['challenges'],
        summary: 'Leave a challenge (idempotent)',
        description:
          '204 whether or not you were a member. 409 CHALLENGE_ENDED once the challenge has ended (results are frozen). ' +
          'Send `{}` as a JSON body.',
        security,
        params: ChallengeId,
        body: Type.Ref('EmptyRequest'),
        response: { 204: Type.Null(), ...errorResponses(400, 401, 404, 409, 415) },
      },
    },
    async (request, reply) => {
      const { challengeId } = request.params as { challengeId: string };
      await challenges.leave(currentUserId(request), challengeId);
      return reply.status(204).send();
    },
  );
}
