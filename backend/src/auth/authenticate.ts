import type { FastifyReply, FastifyRequest } from 'fastify';
import type { AppContext } from '../app.js';
import { Errors } from '../http/errors.js';
import { verifyAccessToken } from './tokens.js';

declare module 'fastify' {
  interface FastifyRequest {
    /** Authenticated user id, set by the auth hooks. null for anonymous requests. */
    userId: string | null;
  }
}

function bearer(request: FastifyRequest): string | null | undefined {
  const header = request.headers.authorization;
  if (header === undefined) return undefined;
  const m = /^Bearer ([A-Za-z0-9._~+/-]+=*)$/.exec(header);
  return m ? m[1]! : null;
}

async function resolveUser(ctx: AppContext, token: string): Promise<string | null> {
  const userId = await verifyAccessToken(ctx.config.jwt, token, ctx.now());
  if (!userId) return null;
  // The token may outlive the account (deleted or disabled): confirm it still exists.
  const user = await ctx.db
    .selectFrom('users')
    .select(['id'])
    .where('id', '=', userId)
    .where('status', '=', 'active')
    .executeTakeFirst();
  return user?.id ?? null;
}

/** Route hook: the request must carry a valid access token. */
export function requireAuth(ctx: AppContext) {
  return async (request: FastifyRequest, _reply: FastifyReply) => {
    const token = bearer(request);
    if (!token) throw Errors.unauthorized();
    const userId = await resolveUser(ctx, token);
    if (!userId) throw Errors.unauthorized('Session expired or invalid. Please sign in again.');
    request.userId = userId;
  };
}

/**
 * Route hook for public routes that add per-user details when signed in. No header means
 * anonymous; a header with a bad token is still a 401, so clients know to refresh.
 */
export function optionalAuth(ctx: AppContext) {
  return async (request: FastifyRequest, _reply: FastifyReply) => {
    const token = bearer(request);
    if (token === undefined) return;
    if (!token) throw Errors.unauthorized();
    const userId = await resolveUser(ctx, token);
    if (!userId) throw Errors.unauthorized('Session expired or invalid. Please sign in again.');
    request.userId = userId;
  };
}

export function currentUserId(request: FastifyRequest): string {
  if (!request.userId) throw Errors.unauthorized();
  return request.userId;
}
