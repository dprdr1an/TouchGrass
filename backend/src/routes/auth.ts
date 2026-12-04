import { Type } from 'typebox';
import type { FastifyInstance } from 'fastify';
import type { AppContext } from '../app.js';
import { currentUserId, requireAuth } from '../auth/authenticate.js';
import { presentUser } from '../http/presenters.js';
import { errorResponses } from '../http/schemas.js';
import type { AuthResult, AuthService } from '../services/auth-service.js';

const Email = Type.String({ format: 'email', maxLength: 254, examples: ['sam@example.com'] });
const Password = Type.String({ minLength: 8, maxLength: 128 });
const RefreshBody = Type.Object({ refreshToken: Type.String({ minLength: 20, maxLength: 200 }) }, { additionalProperties: false });

const authResult = (r: AuthResult) => ({ user: presentUser(r.user), tokens: r.tokens });

export function registerAuthRoutes(app: FastifyInstance, ctx: AppContext, auth: AuthService): void {
  const limited = { rateLimit: { max: ctx.config.authRateLimitPerMinute, timeWindow: '1 minute' } };

  app.post(
    '/api/v1/auth/register',
    {
      config: limited,
      schema: {
        tags: ['auth'],
        summary: 'Create an account and start a session',
        body: Type.Object(
          {
            firstName: Type.String({ minLength: 1, maxLength: 50 }),
            lastName: Type.Optional(Type.Union([Type.String({ maxLength: 50 }), Type.Null()])),
            email: Email,
            password: Password,
            timezone: Type.String({ minLength: 1, maxLength: 64, examples: ['Asia/Manila'] }),
          },
          { additionalProperties: false },
        ),
        response: { 201: Type.Ref('AuthResponse'), ...errorResponses(400, 409, 429) },
      },
    },
    async (request, reply) => {
      const body = request.body as { firstName: string; lastName?: string | null; email: string; password: string; timezone: string };
      const result = await auth.register(body);
      return reply.status(201).send(authResult(result));
    },
  );

  app.post(
    '/api/v1/auth/login',
    {
      config: limited,
      schema: {
        tags: ['auth'],
        summary: 'Sign in with email and password',
        body: Type.Object({ email: Email, password: Type.String({ minLength: 1, maxLength: 128 }) }, { additionalProperties: false }),
        response: { 200: Type.Ref('AuthResponse'), ...errorResponses(400, 401, 429) },
      },
    },
    async (request) => {
      const { email, password } = request.body as { email: string; password: string };
      return authResult(await auth.login(email, password));
    },
  );

  app.post(
    '/api/v1/auth/refresh',
    {
      config: limited,
      schema: {
        tags: ['auth'],
        summary: 'Exchange a refresh token for a new token pair (rotation)',
        body: RefreshBody,
        response: { 200: Type.Ref('AuthResponse'), ...errorResponses(400, 401, 429) },
      },
    },
    async (request) => {
      const { refreshToken } = request.body as { refreshToken: string };
      return authResult(await auth.refresh(refreshToken));
    },
  );

  app.post(
    '/api/v1/auth/logout',
    {
      preHandler: requireAuth(ctx),
      schema: {
        tags: ['auth'],
        summary: "Revoke this device's session",
        security: [{ bearerAuth: [] }],
        body: RefreshBody,
        response: { 204: Type.Null(), ...errorResponses(400, 401) },
      },
    },
    async (request, reply) => {
      const { refreshToken } = request.body as { refreshToken: string };
      await auth.logout(currentUserId(request), refreshToken);
      return reply.status(204).send();
    },
  );
}
