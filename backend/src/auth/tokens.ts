import { createHash, randomBytes } from 'node:crypto';
import { SignJWT, jwtVerify } from 'jose';
import type { JwtConfig } from '../config.js';

export interface AccessToken {
  token: string;
  expiresAt: Date;
}

/** Short-lived EdDSA JWT. Only `sub` (user id) is trusted from it; everything else is loaded. */
export async function signAccessToken(jwt: JwtConfig, userId: string, now: Date): Promise<AccessToken> {
  const iat = Math.floor(now.getTime() / 1000);
  const exp = iat + jwt.accessTtlSeconds;
  const token = await new SignJWT({})
    .setProtectedHeader({ alg: 'EdDSA', typ: 'at+jwt' })
    .setSubject(userId)
    .setIssuer(jwt.issuer)
    .setAudience(jwt.audience)
    .setIssuedAt(iat)
    .setExpirationTime(exp)
    .sign(jwt.privateKey);
  return { token, expiresAt: new Date(exp * 1000) };
}

/** Returns the user id, or null for any invalid, expired or foreign token. */
export async function verifyAccessToken(jwt: JwtConfig, token: string, now: Date): Promise<string | null> {
  try {
    const { payload } = await jwtVerify(token, jwt.publicKey, {
      issuer: jwt.issuer,
      audience: jwt.audience,
      algorithms: ['EdDSA'],
      typ: 'at+jwt',
      currentDate: now,
    });
    return typeof payload.sub === 'string' ? payload.sub : null;
  } catch {
    return null;
  }
}

/** Opaque refresh token: 256 random bits. Only its SHA-256 hash is stored. */
export function newRefreshToken(): { token: string; hash: string } {
  const token = randomBytes(32).toString('base64url');
  return { token, hash: hashRefreshToken(token) };
}

export function hashRefreshToken(token: string): string {
  return createHash('sha256').update(token).digest('hex');
}
