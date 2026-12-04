/**
 * Runs a local PostgreSQL for development without Docker, using the `embedded-postgres`
 * binaries from npm. Data persists in ./.pgdata (git-ignored). Stop with Ctrl+C.
 * Matches the default DATABASE_URL in .env.example.
 */
import { existsSync } from 'node:fs';
import { resolve } from 'node:path';
import EmbeddedPostgres from 'embedded-postgres';

const port = Number(process.env.DEV_DB_PORT ?? 5433);
const dataDir = resolve('.pgdata');
const firstRun = !existsSync(dataDir);

const pg = new EmbeddedPostgres({
  databaseDir: dataDir,
  port,
  user: 'touchgrass',
  password: 'touchgrass',
  persistent: true,
  onLog: () => {},
});

if (firstRun) await pg.initialise();
await pg.start();
if (firstRun) await pg.createDatabase('touchgrass');

console.log(`PostgreSQL running: postgres://touchgrass:touchgrass@localhost:${port}/touchgrass`);
console.log('Press Ctrl+C to stop.');

const stop = async () => {
  await pg.stop();
  process.exit(0);
};
process.on('SIGINT', () => void stop());
process.on('SIGTERM', () => void stop());
