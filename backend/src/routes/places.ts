import { Type } from 'typebox';
import type { FastifyInstance, FastifyRequest } from 'fastify';
import type { AppContext } from '../app.js';
import { requireAuth } from '../auth/authenticate.js';
import { AppError, Errors } from '../http/errors.js';
import { errorResponses } from '../http/schemas.js';
import { PlacesConfigError, PlacesUpstreamError, type Place, type PlacesProvider } from '../places/provider.js';

const Lat = Type.Number({ minimum: -90, maximum: 90 });
const Lng = Type.Number({ minimum: -180, maximum: 180 });

/**
 * Nearby/text place search through the configured provider. The device's location is used
 * for this one request only: it isn't stored, and it's stripped from request logs (see
 * app.ts). Results aren't cached. Signed-in users only, rate-limited per user, to protect
 * the paid quota.
 */
export function registerPlacesRoutes(app: FastifyInstance, ctx: AppContext, provider: PlacesProvider): void {
  const security = [{ bearerAuth: [] }];
  const limit = {
    rateLimit: {
      max: ctx.config.places.perUserPerMinute,
      timeWindow: '1 minute',
      hook: 'preHandler' as const,
      keyGenerator: (req: FastifyRequest) => req.userId ?? req.ip,
    },
  };
  const response = {
    200: Type.Object({
      provider: Type.String(),
      attribution: Type.String({ description: 'Show this next to the results (provider terms)' }),
      items: Type.Array(Type.Ref('Place')),
    }),
    ...errorResponses(400, 401, 429, 502, 503),
  };

  const run = async (reply: import('fastify').FastifyReply, work: () => Promise<Place[]>) => {
    try {
      const items = await work();
      reply.header('cache-control', 'no-store');
      return { provider: provider.name, attribution: provider.attribution, items };
    } catch (err) {
      if (err instanceof AppError) throw err;
      if (err instanceof PlacesConfigError) {
        reply.log.warn(
          { upstreamStatus: err.upstreamStatus },
          'places provider rejected the server configuration: check GOOGLE_PLACES_API_KEY, that Places API (New) is enabled, billing, and key restrictions',
        );
        throw Errors.placesMisconfigured();
      }
      if (err instanceof PlacesUpstreamError) {
        reply.log.warn({ upstreamStatus: err.upstreamStatus }, 'places provider error');
        throw Errors.placesUpstream();
      }
      throw err;
    }
  };

  app.get(
    '/api/v1/places/status',
    {
      preHandler: requireAuth(ctx),
      schema: {
        tags: ['places'],
        summary: 'Whether place search is switched on for this server',
        description:
          'Lets the app show "not set up" before asking for location permission. Reflects configuration only; ' +
          'a well-formed key that Google rejects still surfaces as 503 PLACES_MISCONFIGURED on search.',
        security,
        response: {
          200: Type.Object({
            enabled: Type.Boolean(),
            provider: Type.String(),
            attribution: Type.String({ description: 'Show next to results; empty when disabled' }),
            reason: Type.Union([Type.Literal('disabled'), Type.Literal('misconfigured'), Type.Null()], {
              description: 'Why search is unavailable: disabled = PLACES_PROVIDER=none; misconfigured = provider chosen but no usable server key. Null when enabled.',
            }),
          }),
          ...errorResponses(401),
        },
      },
    },
    async () => ({
      enabled: provider.enabled,
      provider: provider.name,
      attribution: provider.attribution,
      reason: provider.unavailableReason,
    }),
  );

  app.get(
    '/api/v1/places/nearby',
    {
      preHandler: requireAuth(ctx),
      config: limit,
      schema: {
        tags: ['places'],
        summary: 'Outdoor places near a point (parks, trails, campgrounds)',
        description: '503 PLACES_DISABLED when no provider is configured, 503 PLACES_MISCONFIGURED when the provider rejects the server key/project. The location is not stored.',
        security,
        querystring: Type.Object(
          { lat: Lat, lng: Lng, radius: Type.Optional(Type.Integer({ minimum: 100, maximum: 20000, default: 3000 })) },
          { additionalProperties: false },
        ),
        response,
      },
    },
    async (request, reply) => {
      const { lat, lng, radius = 3000 } = request.query as { lat: number; lng: number; radius?: number };
      return run(reply, () => provider.nearby({ lat, lng, radiusMeters: radius, maxResults: 20 }));
    },
  );

  app.get(
    '/api/v1/places/search',
    {
      preHandler: requireAuth(ctx),
      config: limit,
      schema: {
        tags: ['places'],
        summary: 'Search places by text (manual fallback when location is off)',
        description: 'Optional lat/lng bias results toward a point. 503 PLACES_DISABLED when no provider is configured.',
        security,
        querystring: Type.Object(
          { q: Type.String({ minLength: 2, maxLength: 100 }), lat: Type.Optional(Lat), lng: Type.Optional(Lng) },
          { additionalProperties: false },
        ),
        response,
      },
    },
    async (request, reply) => {
      const { q, lat, lng } = request.query as { q: string; lat?: number; lng?: number };
      const hasPoint = lat !== undefined && lng !== undefined;
      return run(reply, () =>
        provider.search({ query: q.trim(), ...(hasPoint ? { lat, lng, radiusMeters: 20000 } : {}), maxResults: 20 }),
      );
    },
  );
}
