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

export type PlacesProviderName = 'none' | 'google';

export interface PlacesConfig {
  provider: PlacesProviderName;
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
  if (!['none', 'google'].includes(placesProvider)) problems.push('PLACES_PROVIDER must be none or google');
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
      googleApiKey,
      includedTypes,
      perUserPerMinute: placesPerMinute,
    },
  };
}

/** Loads ./.env into process.env (existing variables win). Used by CLIs and the server only. */
export function loadDotEnv(path = '.env'): void {
  try {
    process.loadEnvFile(path);
  } catch (err) {
    if ((err as NodeJS.ErrnoException).code !== 'ENOENT') throw err;
  }
}
