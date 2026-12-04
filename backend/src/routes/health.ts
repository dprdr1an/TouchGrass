import { sql } from 'kysely';
import { Type } from 'typebox';
import type { FastifyInstance } from 'fastify';
import type { AppContext } from '../app.js';
import { errorResponses } from '../http/schemas.js';

const HealthSchema = Type.Object({ status: Type.Literal('ok'), database: Type.Optional(Type.Literal('ok')) });

export function registerHealthRoutes(app: FastifyInstance, ctx: AppContext): void {
  // Liveness: the process is up. Doesn't touch dependencies, so it can't cascade failures.
  app.get(
    '/health/live',
    { schema: { tags: ['health'], summary: 'Liveness probe', response: { 200: HealthSchema } } },
    async () => ({ status: 'ok' as const }),
  );

  // Readiness: the API can serve requests (database reachable).
  const ready = async (_req: unknown, reply: import('fastify').FastifyReply) => {
    try {
      await sql`select 1`.execute(ctx.db);
      return { status: 'ok' as const, database: 'ok' as const };
    } catch {
      return reply.status(503).send({
        error: { code: 'SERVICE_UNAVAILABLE', message: 'Database is unreachable.' },
        requestId: (_req as { id: string }).id,
      });
    }
  };
  const readySchema = {
    tags: ['health'],
    summary: 'Readiness probe (checks the database)',
    response: { 200: HealthSchema, ...errorResponses(503) },
  };
  app.get('/health', { schema: readySchema }, ready);
  app.get('/health/ready', { schema: readySchema }, ready);
}
