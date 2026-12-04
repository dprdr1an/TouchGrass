import { hash, verify } from '@node-rs/argon2';

// Algorithm.Argon2id (a const enum, so it can't be imported under verbatimModuleSyntax).
const ARGON2ID = 2;

/** argon2id with the OWASP-recommended baseline (19 MiB memory, 2 iterations, 1 lane). */
const OPTIONS = { algorithm: ARGON2ID, memoryCost: 19_456, timeCost: 2, parallelism: 1 } as const;

export function hashPassword(password: string): Promise<string> {
  return hash(password, OPTIONS);
}

export async function verifyPassword(passwordHash: string, password: string): Promise<boolean> {
  try {
    return await verify(passwordHash, password);
  } catch {
    return false;
  }
}

let dummyHash: Promise<string> | undefined;
/**
 * Verifies against a throwaway hash so a login for an unknown email takes about as long as one
 * for a real account (no user enumeration by timing).
 */
export async function burnPasswordCheck(password: string): Promise<void> {
  dummyHash ??= hashPassword('touch-grass-timing-equaliser');
  await verifyPassword(await dummyHash, password);
}
