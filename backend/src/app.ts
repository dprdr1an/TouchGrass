import { randomUUID } from 'node:crypto';
import Fastify, { type FastifyError, type FastifyInstance } from 'fastify';
import swagger from '@fastify/swagger';
import swaggerUi from '@fastify/swagger-ui';
import rateLimit from '@fastify/rate-limit';
import type { TypeBoxTypeProvider } from '@fastify/type-provider-typebox';
import type { Config } from './config.js';
import type { Database } from './db/database.js';
import { AppError, type ErrorDetail, type ErrorEnvelope } from './http/errors.js';
import { ErrorEnvelopeSchema } from './http/schemas.js';
import { SHARED_SCHEMAS } from './http/api-schemas.js';
import { registerHealthRoutes } from './routes/health.js';
import { registerAuthRoutes } from './routes/auth.js';
import { registerMeRoutes } from './routes/me.js';
import { registerQuestRoutes } from './routes/quests.js';
import { registerMyQuestRoutes } from './routes/my-quests.js';
import { registerMeFeedRoutes } from './routes/me-feed.js';
import { registerProgressRoutes } from './routes/progress.js';
import { registerChallengeRoutes } from './routes/challenges.js';
import { registerPlacesRoutes } from './routes/places.js';
import { createPlacesProvider, looksLikeGoogleApiKey, type PlacesProvider } from './places/index.js';
import { OutdoorService } from './services/outdoor-service.js';
import { WeeklyProgressService } from './services/weekly-progress-service.js';
import { ChallengeService } from './services/challenge-service.js';
import { AuthService } from './services/auth-service.js';
import { QuestService } from './services/quest-service.js';
import { QuestLifecycleService } from './services/quest-lifecycle-service.js';

export interface AppDeps {
  config: Config;
  db: Database;
  /** Injectable clock so date-boundary rules (streaks, expiry) are testable. */
  clock?: () => Date;
  /** Override the configured places provider (tests use a fake; no network). */
  placesProvider?: PlacesProvider;
}

export interface AppContext {
  config: Config;
  db: Database;
  now: () => Date;
}


/** Log paths that must never be written, whatever the log level. */
export const REDACT_PATHS = [
  'req.headers.authorization',
  'req.headers.cookie',
  '*.password',
  '*.currentPassword',
  '*.refreshToken',
  '*.accessToken',
  '*.email',
  '*.token',
];

/**
 * Request URLs as logged. Place searches carry the user's location or search text in the
 * query string, so for /places routes only the path is logged.
 */
export function loggableUrl(url: string): string {
  return url.startsWith('/api/v1/places') ? url.split('?')[0]! : url;
}

function envelope(requestId: string, code: ErrorEnvelope['error']['code'], message: string, details?: ErrorDetail[]): ErrorEnvelope {
  return { error: details && details.length > 0 ? { code, message, details } : { code, message }, requestId };
}

export async function buildApp(deps: AppDeps): Promise<FastifyInstance> {
  const { config } = deps;
  const ctx: AppContext = { config, db: deps.db, now: deps.clock ?? (() => new Date()) };

  const app = Fastify({
    logger:
      config.logLevel === 'silent'
        ? false
        : {
            level: config.logLevel,
            redact: { paths: REDACT_PATHS, censor: '[redacted]' },
            serializers: {
              req: (req: { method: string; url: string; hostname?: string; ip?: string }) => ({
                method: req.method,
                url: loggableUrl(req.url),
                hostname: req.hostname,
                remoteAddress: req.ip,
              }),
            },
          },
    genReqId: () => randomUUID(),
    requestIdHeader: false, // never trust a client-supplied request id
    bodyLimit: 16 * 1024,
    trustProxy: config.trustProxy,
    ajv: { customOptions: { removeAdditional: 'all', coerceTypes: 'array', useDefaults: true } },
  }).withTypeProvider<TypeBoxTypeProvider>();

  app.addSchema(ErrorEnvelopeSchema);
  for (const schema of SHARED_SCHEMAS) app.addSchema(schema);
  app.decorateRequest('userId', null);

  app.addHook('onSend', async (request, reply) => {
    reply.header('x-request-id', request.id);
  });

  await app.register(rateLimit, {
    global: false,
    errorResponseBuilder: (_req, context) =>
      new AppError(429, 'RATE_LIMITED', `Too many attempts. Try again in ${Math.ceil(context.ttl / 1000)} seconds.`),
  });

  await app.register(swagger, {
    openapi: {
      openapi: '3.1.0',
      info: {
        title: 'Touch Grass API',
        version: '1.0.0',
        description: 'REST API for the Touch Grass Android app. All user-owned routes are scoped to the bearer token.',
      },
      servers: [{ url: 'http://localhost:8080', description: 'Local development' }],
      components: {
        securitySchemes: { bearerAuth: { type: 'http', scheme: 'bearer', bearerFormat: 'JWT' } },
      },
    },
    refResolver: {
      buildLocalReference: (json, _baseUri, _fragment, i) => (typeof json.$id === 'string' ? json.$id : `def-${i}`),
    },
  });
  if (config.env !== 'production') {
    await app.register(swaggerUi, { routePrefix: '/docs' });
  }

  app.setErrorHandler((err: FastifyError, request, reply) => {
    const id = request.id;
    if (err instanceof AppError) {
      if (err.headers) reply.headers(err.headers);
      return reply.status(err.statusCode).send(envelope(id, err.code, err.message, err.details));
    }
    if (err.validation) {
      const details = err.validation.map((v) => {
        const path = (v.instancePath ?? '').replace(/^\//, '').replace(/\//g, '.');
        const missing = (v.params as { missingProperty?: string } | undefined)?.missingProperty;
        return { field: path || missing || err.validationContext, message: v.message ?? 'is invalid' };
      });
      return reply.status(400).send(envelope(id, 'VALIDATION_ERROR', 'Some fields are invalid.', details));
    }
    switch (err.code) {
      case 'FST_ERR_CTP_BODY_TOO_LARGE':
        return reply.status(413).send(envelope(id, 'PAYLOAD_TOO_LARGE', 'Request body is too large.'));
      case 'FST_ERR_CTP_INVALID_MEDIA_TYPE':
        return reply
          .status(415)
          .send(envelope(id, 'UNSUPPORTED_MEDIA_TYPE', 'Send a JSON body with Content-Type: application/json ({} when there is no input).'));
      case 'FST_ERR_CTP_EMPTY_JSON_BODY':
      case 'FST_ERR_CTP_INVALID_JSON_BODY':
        return reply.status(400).send(envelope(id, 'BAD_REQUEST', 'The JSON body is missing or invalid. Send {} when there is no input.'));
      default:
        break;
    }
    if (err.statusCode === 429) {
      return reply.status(429).send(envelope(id, 'RATE_LIMITED', 'Too many requests.'));
    }
    if (err.statusCode && err.statusCode >= 400 && err.statusCode < 500) {
      return reply.status(400).send(envelope(id, 'BAD_REQUEST', 'The request could not be read.'));
    }
    request.log.error({ err }, 'unhandled error');
    return reply.status(500).send(envelope(id, 'INTERNAL', 'Something went wrong. Please try again.'));
  });

  app.setNotFoundHandler((request, reply) => {
    reply.status(404).send(envelope(request.id, 'NOT_FOUND', 'Route not found.'));
  });

  const auth = new AuthService(ctx);
  registerHealthRoutes(app, ctx);
  registerAuthRoutes(app, ctx, auth);
  registerMeRoutes(app, ctx, auth);
  registerQuestRoutes(app, ctx, new QuestService(ctx));
  registerMyQuestRoutes(app, ctx, new QuestLifecycleService(ctx));
  registerMeFeedRoutes(app, ctx);
  const outdoor = new OutdoorService(ctx);
  registerProgressRoutes(app, ctx, outdoor, new WeeklyProgressService(ctx, outdoor));
  registerChallengeRoutes(app, ctx, new ChallengeService(ctx));
  if (!deps.placesProvider && config.places.provider === 'google' && !looksLikeGoogleApiKey(config.places.googleApiKey)) {
    // Never log the value itself.
    app.log.warn(
      'GOOGLE_PLACES_API_KEY does not look like a Google Cloud API key (39 characters starting with "AIza"). ' +
        'Place search will answer 503 PLACES_MISCONFIGURED until a real server key is set. See docs/MAPS_AND_PLACES.md.',
    );
  }
  if (!deps.placesProvider && config.places.provider === 'osm' && !config.places.overpass.contact) {
    app.log.warn(
      'PLACES_PROVIDER=osm needs OSM_CONTACT (your email or project URL) so Overpass requests identify the app. ' +
        'Place search will answer 503 PLACES_MISCONFIGURED until it is set. See docs/MAPS_AND_PLACES.md.',
    );
  }
  registerPlacesRoutes(app, ctx, deps.placesProvider ?? createPlacesProvider(config.places));

  return app;
}
