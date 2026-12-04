import { ConfigError, loadConfig, loadDotEnv } from './config.js';
import { createDatabase } from './db/database.js';
import { buildApp } from './app.js';

loadDotEnv();

let config;
try {
  config = loadConfig();
} catch (err) {
  // Fail fast and clearly; never start with partial configuration.
  console.error(err instanceof ConfigError ? err.message : err);
  process.exit(1);
}

const db = createDatabase(config.databaseUrl);
const app = await buildApp({ config, db });

const shutdown = async (signal: string) => {
  app.log.info({ signal }, 'shutting down');
  await app.close();
  await db.destroy();
  process.exit(0);
};
process.on('SIGTERM', () => void shutdown('SIGTERM'));
process.on('SIGINT', () => void shutdown('SIGINT'));

try {
  await app.listen({ host: config.host, port: config.port });
} catch (err) {
  app.log.error({ err }, 'failed to start');
  await db.destroy();
  process.exit(1);
}
