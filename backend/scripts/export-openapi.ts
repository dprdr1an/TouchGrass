/** Writes openapi.json from the live route schemas (no database connection is opened). */
import { generateKeyPairSync } from 'node:crypto';
import { writeFileSync } from 'node:fs';
import { buildApp } from '../src/app.js';
import { loadConfig } from '../src/config.js';
import { createDatabase } from '../src/db/database.js';

const { privateKey } = generateKeyPairSync('ed25519');
const config = loadConfig({
  NODE_ENV: 'development',
  LOG_LEVEL: 'silent',
  DATABASE_URL: 'postgres://unused:unused@localhost:1/unused',
  JWT_PRIVATE_KEY: privateKey.export({ type: 'pkcs8', format: 'pem' }).toString(),
});
const db = createDatabase(config.databaseUrl);
const app = await buildApp({ config, db });
await app.ready();
writeFileSync('openapi.json', JSON.stringify(app.swagger(), null, 2) + '\n');
await app.close();
await db.destroy();
console.log('Wrote openapi.json');
