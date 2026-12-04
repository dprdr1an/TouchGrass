/**
 * Creates .env from .env.example (if missing) and fills JWT_PRIVATE_KEY with a fresh Ed25519
 * key for local development. The key stays in the git-ignored .env file only.
 */
import { generateKeyPairSync } from 'node:crypto';
import { copyFileSync, existsSync, readFileSync, writeFileSync } from 'node:fs';

if (!existsSync('.env')) copyFileSync('.env.example', '.env');

const { privateKey } = generateKeyPairSync('ed25519');
const pem = privateKey.export({ type: 'pkcs8', format: 'pem' }).toString().trim().replace(/\n/g, '\\n');

const lines = readFileSync('.env', 'utf8').split('\n');
let replaced = false;
const out = lines.map((line) => {
  if (line.startsWith('JWT_PRIVATE_KEY=')) {
    replaced = true;
    return `JWT_PRIVATE_KEY=${pem}`;
  }
  return line;
});
if (!replaced) out.push(`JWT_PRIVATE_KEY=${pem}`);
writeFileSync('.env', out.join('\n'), { mode: 0o600 });
console.log('Wrote a new development JWT_PRIVATE_KEY to .env (existing access tokens are now invalid).');
