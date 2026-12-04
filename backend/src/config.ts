import { createPrivateKey, createPublicKey, type KeyObject } from 'node:crypto';

export type AppEnv = 'development' | 'test' | 'production';

export interface JwtConfig {
  privateKey: KeyObject;
  publicKey: KeyObject;
  issuer: string;
  audience: string;
  accessTtlSeconds: number;
  refreshTtlSeconds: number;
}

export type PlacesProviderName = 'none' | 'google' | 'osm';

/** OpenStreetMap search through an Overpass API instance (PLACES_PROVIDER=osm). No key needed. */
export interface OverpassConfig {
  /** Interpreter endpoint, e.g. https://overpass-api.de/api/interpreter */
  url: string;
  /**
   * Maintainer contact (email or URL) put in the User-Agent, as the public instances ask apps to
   * identify themselves. Null when unset or still the .env.example placeholder: search is then
   * reported as "misconfigured" and no request is sent.
   */
  contact: string | null;
  /** How long identical searches are answered from memory (seconds). */
  cacheTtlSeconds: number;
  /** Server-wide cap on Overpass requests per UTC day (cache hits don't count). */
  maxRequestsPerDay: number;
  /** Client-side timeout per Overpass request (seconds); the query's own [timeout] is a bit lower. */
  timeoutSeconds: number;
}

export interface PlacesConfig {
  provider: PlacesProviderName;
  overpass: OverpassConfig;
  /** Server-side key (restrict it by IP and to Places API (New)). Never sent to clients. */
  googleApiKey: string | null;
  /** Place types used for "nearby" (Places API (New) Table A types). */
  includedTypes: string[];
  /** Per-user requests per minute to the places endpoints (protects the paid quota). */
  perUserPerMinute: number;
}

export interface Config {
  env: AppEnv;
  host: string;
  port: number;
  logLevel: string;
  databaseUrl: string;
  jwt: JwtConfig;
  authRateLimitPerMinute: number;
  trustProxy: boolean;
  places: PlacesConfig;
}

export class ConfigError extends Error {
  constructor(public readonly problems: string[]) {
    super(`Invalid configuration:\n  - ${problems.join('\n  - ')}`);
    this.name = 'ConfigError';
  }
}

const DURATION = /^(\d+)\s*([smhd])$/;
const UNIT_SECONDS: Record<string, number> = { s: 1, m: 60, h: 3600, d: 86400 };

/** Parses "15m", "30d", "3600s" into seconds. */
export function parseDuration(value: string): number | null {
  const m = DURATION.exec(value.trim());
  if (!m) return null;
  const seconds = Number(m[1]) * UNIT_SECONDS[m[2]!]!;
  return seconds > 0 ? seconds : null;
}

/** Turns a PEM stored on one line with literal "\n" back into a multi-line PEM. */
function normalizePem(value: string): string {
  return value.includes('\\n') ? value.replace(/\\n/g, '\n') : value;
}

/**
 * Reads configuration from environment variables. Collects every problem and throws a single
 * ConfigError so a misconfigured deployment fails at startup with a complete list.
 */
export function loadConfig(env: NodeJS.ProcessEnv = process.env): Config {
  const problems: string[] = [];
  const appEnv = (env.NODE_ENV ?? 'development') as AppEnv;
  if (!['development', 'test', 'production'].includes(appEnv)) {
    problems.push(`NODE_ENV must be development, test or production (got "${env.NODE_ENV}")`);
  }
  const isProd = appEnv === 'production';

  const port = Number(env.PORT ?? 8080);
  if (!Number.isInteger(port) || port < 1 || port > 65535) problems.push('PORT must be an integer 1-65535');

  const databaseUrl = env.DATABASE_URL ?? '';
  if (!databaseUrl) problems.push('DATABASE_URL is required');
  else if (!/^postgres(ql)?:\/\//.test(databaseUrl)) problems.push('DATABASE_URL must be a postgres:// URL');

  const issuer = env.JWT_ISSUER ?? (isProd ? '' : 'touchgrass-api-dev');
  const audience = env.JWT_AUDIENCE ?? (isProd ? '' : 'touchgrass-android');
  if (!issuer) problems.push('JWT_ISSUER is required in production');
  if (!audience) problems.push('JWT_AUDIENCE is required in production');

  const accessTtlSeconds = parseDuration(env.ACCESS_TOKEN_TTL ?? '15m');
  const refreshTtlSeconds = parseDuration(env.REFRESH_TOKEN_TTL ?? '30d');
  if (accessTtlSeconds === null) problems.push('ACCESS_TOKEN_TTL must look like 15m, 1h or 900s');
  if (refreshTtlSeconds === null) problems.push('REFRESH_TOKEN_TTL must look like 30d or 720h');
  if (accessTtlSeconds !== null && accessTtlSeconds > 3600) {
    problems.push('ACCESS_TOKEN_TTL must be at most 1h (access tokens are short-lived)');
  }

  let privateKey: KeyObject | undefined;
  let publicKey: KeyObject | undefined;
  const pem = env.JWT_PRIVATE_KEY ?? '';
  if (!pem) {
    problems.push('JWT_PRIVATE_KEY is required (run `npm run keys:dev` for a local development key)');
  } else {
    try {
      privateKey = createPrivateKey(normalizePem(pem));
      if (privateKey.asymmetricKeyType !== 'ed25519') {
        problems.push('JWT_PRIVATE_KEY must be an Ed25519 private key');
      } else {
        publicKey = createPublicKey(privateKey);
      }
    } catch {
      problems.push('JWT_PRIVATE_KEY is not a valid PEM private key');
    }
  }

  const authRateLimitPerMinute = Number(env.AUTH_RATE_LIMIT_PER_MINUTE ?? 10);
  if (!Number.isInteger(authRateLimitPerMinute) || authRateLimitPerMinute < 1) {
    problems.push('AUTH_RATE_LIMIT_PER_MINUTE must be a positive integer');
  }

  const placesProvider = (env.PLACES_PROVIDER ?? 'none') as PlacesProviderName;
  if (!['none', 'google', 'osm'].includes(placesProvider)) problems.push('PLACES_PROVIDER must be none, google or osm');
  const overpassUrl = env.OVERPASS_URL?.trim() || DEFAULT_OVERPASS_URL;
  if (!isHttpsUrl(overpassUrl)) problems.push('OVERPASS_URL must be an https:// URL');
  const osmContactRaw = env.OSM_CONTACT?.trim() ?? '';
  const osmContact = isPlaceholderContact(osmContactRaw) ? null : osmContactRaw;
  if (osmContact !== null && (osmContact.length > 200 || /[\r\n]/.test(osmContact))) {
    problems.push('OSM_CONTACT must be a single line (an email address or URL)');
  }
  // Parks and trails rarely change, so an hour of caching saves a lot of public Overpass load.
  const overpassCacheTtl = Number(env.OVERPASS_CACHE_TTL_SECONDS ?? 3600);
  if (!Number.isInteger(overpassCacheTtl) || overpassCacheTtl < 0 || overpassCacheTtl > 86400) {
    problems.push('OVERPASS_CACHE_TTL_SECONDS must be an integer from 0 to 86400');
  }
  // Default follows the main instance's guidance for regular, automated use: about 100 queries a day
  // (its one-off limit of 10,000 divided by 100), counted across all of this app's users.
  const overpassPerDay = Number(env.OVERPASS_MAX_REQUESTS_PER_DAY ?? 100);
  if (!Number.isInteger(overpassPerDay) || overpassPerDay < 1 || overpassPerDay > 10000) {
    problems.push('OVERPASS_MAX_REQUESTS_PER_DAY must be an integer from 1 to 10000');
  }
  const overpassTimeout = Number(env.OVERPASS_TIMEOUT_SECONDS ?? 25);
  if (!Number.isInteger(overpassTimeout) || overpassTimeout < 5 || overpassTimeout > 120) {
    problems.push('OVERPASS_TIMEOUT_SECONDS must be an integer from 5 to 120');
  }
  const googleApiKey = env.GOOGLE_PLACES_API_KEY?.trim() || null;
  if (placesProvider === 'google' && !googleApiKey) {
    problems.push('GOOGLE_PLACES_API_KEY is required when PLACES_PROVIDER=google');
  }
  const includedTypes = (env.PLACES_INCLUDED_TYPES ?? 'park,hiking_area,national_park,campground')
    .split(',')
    .map((t) => t.trim())
    .filter((t) => /^[a-z_]+$/.test(t));
  if (includedTypes.length === 0) problems.push('PLACES_INCLUDED_TYPES must list at least one place type');
  const placesPerMinute = Number(env.PLACES_RATE_LIMIT_PER_MINUTE ?? 30);
  if (!Number.isInteger(placesPerMinute) || placesPerMinute < 1) {
    problems.push('PLACES_RATE_LIMIT_PER_MINUTE must be a positive integer');
  }

  if (problems.length > 0) throw new ConfigError(problems);

  return {
    env: appEnv,
    host: env.HOST ?? '0.0.0.0',
    port,
    logLevel: env.LOG_LEVEL ?? (appEnv === 'test' ? 'silent' : 'info'),
    databaseUrl,
    jwt: {
      privateKey: privateKey!,
      publicKey: publicKey!,
      issuer,
      audience,
      accessTtlSeconds: accessTtlSeconds!,
      refreshTtlSeconds: refreshTtlSeconds!,
    },
    authRateLimitPerMinute,
    trustProxy: env.TRUST_PROXY === 'true',
    places: {
      provider: placesProvider,
      overpass: {
        url: overpassUrl,
        contact: osmContact,
        cacheTtlSeconds: overpassCacheTtl,
        maxRequestsPerDay: overpassPerDay,
        timeoutSeconds: overpassTimeout,
      },
      googleApiKey,
      includedTypes,
      perUserPerMinute: placesPerMinute,
    },
  };
}

/** Main public instance, run by FOSSGIS (see the Overpass API page on the OSM wiki). */
export const DEFAULT_OVERPASS_URL = 'https://overpass-api.de/api/interpreter';

function isHttpsUrl(value: string): boolean {
  try {
    return new URL(value).protocol === 'https:';
  } catch {
    return false;
  }
}

/** Empty, or the .env.example placeholder, means "no contact configured". */
export function isPlaceholderContact(value: string): boolean {
  return value === '' || /replace|example\.(com|org)|your[-_ ]?(email|contact)|^changeme$/i.test(value);
}

/** Loads ./.env into process.env (existing variables win). Used by CLIs and the server only. */
export function loadDotEnv(path = '.env'): void {
  try {
    process.loadEnvFile(path);
  } catch (err) {
    if ((err as NodeJS.ErrnoException).code !== 'ENOENT') throw err;
  }
}
