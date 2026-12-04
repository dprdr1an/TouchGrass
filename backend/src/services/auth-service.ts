import { randomUUID } from 'node:crypto';
import type { AppContext } from '../app.js';
import type { Executor } from '../db/database.js';
import type { UserRow } from '../db/types.js';
import { canonicalTimeZone } from '../domain/time.js';
import { AppError, Errors } from '../http/errors.js';
import { LoginThrottle } from '../auth/login-throttle.js';
import { burnPasswordCheck, hashPassword, verifyPassword } from '../auth/passwords.js';
import { hashRefreshToken, newRefreshToken, signAccessToken } from '../auth/tokens.js';

export interface Tokens {
  tokenType: 'Bearer';
  accessToken: string;
  accessTokenExpiresAt: string;
  refreshToken: string;
  refreshTokenExpiresAt: string;
}

export interface AuthResult {
  user: UserRow;
  tokens: Tokens;
}

export interface RegisterInput {
  firstName: string;
  lastName?: string | null;
  email: string;
  password: string;
  timezone: string;
}

export function normalizeEmail(email: string): string {
  return email.trim().toLowerCase();
}

/** Trims and re-checks a name: rejects empty, too long, or control characters. */
export function cleanName(value: string, field: string): string {
  const name = value.trim().replace(/\s+/g, ' ');
  // eslint-disable-next-line no-control-regex
  if (name.length < 1 || name.length > 50 || /[\u0000-\u001f\u007f]/.test(name)) {
    throw Errors.validation('Some fields are invalid.', [{ field, message: 'must be 1-50 characters' }]);
  }
  return name;
}

export function cleanTimeZone(tz: string): string {
  const canonical = canonicalTimeZone(tz.trim());
  if (!canonical) throw Errors.validation('Some fields are invalid.', [{ field: 'timezone', message: 'must be an IANA timezone like Asia/Manila' }]);
  return canonical;
}

function isUniqueViolation(err: unknown, constraint: string): boolean {
  const e = err as { code?: string; constraint?: string };
  return e?.code === '23505' && e.constraint === constraint;
}

export class AuthService {
  constructor(
    private readonly ctx: AppContext,
    private readonly throttle = new LoginThrottle(),
  ) {}

  async register(input: RegisterInput): Promise<AuthResult> {
    const email = normalizeEmail(input.email);
    const firstName = cleanName(input.firstName, 'firstName');
    const lastName = input.lastName ? cleanName(input.lastName, 'lastName') : null;
    const timezone = cleanTimeZone(input.timezone);
    const passwordHash = await hashPassword(input.password);

    try {
      return await this.ctx.db.transaction().execute(async (tx) => {
        const user = await tx
          .insertInto('users')
          .values({ email, password_hash: passwordHash, first_name: firstName, last_name: lastName, timezone, avatar_url: null })
          .returningAll()
          .executeTakeFirstOrThrow();
        await tx
          .insertInto('notifications')
          .values({
            user_id: user.id,
            type: 'welcome',
            title: `Welcome, ${firstName}!`,
            body: 'Your offline era starts now. Pick a quest and go touch some grass.',
            target_type: null,
            target_id: null,
          })
          .execute();
        const tokens = await this.issueTokens(tx, user.id, randomUUID());
        return { user, tokens };
      });
    } catch (err) {
      if (isUniqueViolation(err, 'users_email_key')) throw Errors.emailTaken();
      throw err;
    }
  }

  async login(rawEmail: string, password: string): Promise<AuthResult> {
    const email = normalizeEmail(rawEmail);
    const now = this.ctx.now().getTime();
    if (this.throttle.isBlocked(email, now)) {
      throw new AppError(429, 'RATE_LIMITED', 'Too many failed sign-in attempts. Try again in a few minutes.');
    }
    const user = await this.ctx.db.selectFrom('users').selectAll().where('email', '=', email).executeTakeFirst();
    if (!user) {
      await burnPasswordCheck(password);
      this.throttle.recordFailure(email, now);
      throw Errors.invalidCredentials();
    }
    const ok = await verifyPassword(user.password_hash, password);
    if (!ok || user.status !== 'active') {
      this.throttle.recordFailure(email, now);
      throw Errors.invalidCredentials();
    }
    this.throttle.reset(email);
    const tokens = await this.issueTokens(this.ctx.db, user.id, randomUUID());
    return { user, tokens };
  }

  /**
   * Rotates a refresh token. Presenting an already-rotated (revoked) token is treated as theft:
   * the whole token family is revoked and the user must sign in again.
   */
  async refresh(refreshToken: string): Promise<AuthResult> {
    const tokenHash = hashRefreshToken(refreshToken);
    const now = this.ctx.now();
    const outcome = await this.ctx.db.transaction().execute(async (tx) => {
      const row = await tx.selectFrom('refresh_tokens').selectAll().where('token_hash', '=', tokenHash).forUpdate().executeTakeFirst();
      if (!row) return { kind: 'invalid' as const };
      if (row.revoked_at) {
        await tx
          .updateTable('refresh_tokens')
          .set({ revoked_at: now })
          .where('family_id', '=', row.family_id)
          .where('revoked_at', 'is', null)
          .execute();
        return { kind: 'reused' as const };
      }
      if (row.expires_at.getTime() <= now.getTime()) return { kind: 'invalid' as const };

      const user = await tx.selectFrom('users').selectAll().where('id', '=', row.user_id).where('status', '=', 'active').executeTakeFirst();
      if (!user) return { kind: 'invalid' as const };

      const tokens = await this.issueTokens(tx, user.id, row.family_id, row.id);
      return { kind: 'ok' as const, result: { user, tokens } };
    });
    if (outcome.kind !== 'ok') throw Errors.unauthorized('Session expired or invalid. Please sign in again.');
    return outcome.result;
  }

  /** Revokes the presented refresh token's family (this device's session). Idempotent. */
  async logout(userId: string, refreshToken: string): Promise<void> {
    const row = await this.ctx.db
      .selectFrom('refresh_tokens')
      .select(['family_id'])
      .where('token_hash', '=', hashRefreshToken(refreshToken))
      .where('user_id', '=', userId)
      .executeTakeFirst();
    if (!row) return;
    await this.ctx.db
      .updateTable('refresh_tokens')
      .set({ revoked_at: this.ctx.now() })
      .where('family_id', '=', row.family_id)
      .where('revoked_at', 'is', null)
      .execute();
  }

  /** Permanently deletes the account and everything it owns (FK cascades). */
  async deleteAccount(userId: string, password: string): Promise<void> {
    const user = await this.ctx.db.selectFrom('users').select(['password_hash']).where('id', '=', userId).executeTakeFirst();
    if (!user || !(await verifyPassword(user.password_hash, password))) {
      throw new AppError(403, 'FORBIDDEN', 'Password is incorrect.');
    }
    await this.ctx.db.deleteFrom('users').where('id', '=', userId).execute();
  }

  private async issueTokens(db: Executor, userId: string, familyId: string, rotatedFromId?: string): Promise<Tokens> {
    const now = this.ctx.now();
    const access = await signAccessToken(this.ctx.config.jwt, userId, now);
    const refresh = newRefreshToken();
    const refreshExpiresAt = new Date(now.getTime() + this.ctx.config.jwt.refreshTtlSeconds * 1000);
    const inserted = await db
      .insertInto('refresh_tokens')
      .values({ user_id: userId, family_id: familyId, token_hash: refresh.hash, expires_at: refreshExpiresAt, revoked_at: null, replaced_by: null })
      .returning('id')
      .executeTakeFirstOrThrow();
    if (rotatedFromId) {
      await db.updateTable('refresh_tokens').set({ revoked_at: now, replaced_by: inserted.id }).where('id', '=', rotatedFromId).execute();
    }
    return {
      tokenType: 'Bearer',
      accessToken: access.token,
      accessTokenExpiresAt: access.expiresAt.toISOString(),
      refreshToken: refresh.token,
      refreshTokenExpiresAt: refreshExpiresAt.toISOString(),
    };
  }
}
