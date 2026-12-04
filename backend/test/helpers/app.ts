import { generateKeyPairSync } from 'node:crypto';
import type { FastifyInstance } from 'fastify';
import { buildApp } from '../../src/app.js';
import { loadConfig, type Config } from '../../src/config.js';
import type { Database } from '../../src/db/database.js';
import { runSeed } from '../../src/db/seed/seed.js';
import { createTestDatabase, type TestDatabase } from './db.js';

export function testConfig(databaseUrl: string, overrides: NodeJS.ProcessEnv = {}): Config {
  const { privateKey } = generateKeyPairSync('ed25519');
  return loadConfig({
    NODE_ENV: 'test',
    LOG_LEVEL: 'silent',
    DATABASE_URL: databaseUrl,
    JWT_PRIVATE_KEY: privateKey.export({ type: 'pkcs8', format: 'pem' }).toString(),
    AUTH_RATE_LIMIT_PER_MINUTE: '1000',
    ...overrides,
  });
}

export interface TestApp {
  app: FastifyInstance;
  db: Database;
  testDb: TestDatabase;
  config: Config;
  /** Mutable clock: set `clock.now` to move time in tests. */
  clock: { now: Date };
  close(): Promise<void>;
}

export async function createTestApp(
  options: { seed?: boolean; env?: NodeJS.ProcessEnv; now?: Date; placesProvider?: import('../../src/places/provider.js').PlacesProvider } = {},
): Promise<TestApp> {
  const testDb = await createTestDatabase();
  if (options.seed !== false) await runSeed(testDb.db, { now: options.now ?? new Date() });
  const config = testConfig(testDb.url, options.env);
  const clock = { now: options.now ?? new Date() };
  const app = await buildApp({ config, db: testDb.db, clock: () => clock.now, placesProvider: options.placesProvider });
  await app.ready();
  return {
    app,
    db: testDb.db,
    testDb,
    config,
    clock,
    async close() {
      await app.close();
      await testDb.destroy();
    },
  };
}
