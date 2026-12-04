import { loadDotEnv } from '../../config.js';
import { createDatabase } from '../database.js';
import { runSeed, seedGuard } from './seed.js';

loadDotEnv();

const problem = seedGuard(process.env);
if (problem) {
  console.error(problem);
  process.exit(1);
}

const db = createDatabase(process.env.DATABASE_URL!, { max: 1 });
try {
  const result = await runSeed(db);
  console.log(`Seeded ${result.quests} quests, ${result.achievements} achievements and ${result.challenges} challenges (idempotent upsert).`);
} catch (err) {
  console.error(err instanceof Error ? err.message : err);
  process.exitCode = 1;
} finally {
  await db.destroy();
}
