import { loadDotEnv } from '../config.js';
import { createDatabase } from './database.js';
import { migrateToLatest } from './migrator.js';

loadDotEnv();
// Only DATABASE_URL is needed to migrate; don't require signing keys for this command.
const databaseUrl = process.env.DATABASE_URL;
if (!databaseUrl) {
  console.error('DATABASE_URL is required');
  process.exit(1);
}

const db = createDatabase(databaseUrl, { max: 1 });
try {
  const results = await migrateToLatest(db);
  if (results.length === 0) console.log('Database already up to date.');
  for (const r of results) console.log(`${r.status}: ${r.migrationName}`);
} catch (err) {
  console.error(err instanceof Error ? err.message : err);
  process.exitCode = 1;
} finally {
  await db.destroy();
}
