/**
 * Per-account login throttle (in addition to the per-IP route rate limit). It limits password
 * guessing against one email from many IPs. In-memory: correct for a single API instance only.
 */
export class LoginThrottle {
  private readonly failures = new Map<string, number[]>();

  constructor(
    private readonly maxFailures = 10,
    private readonly windowMs = 15 * 60_000,
  ) {}

  isBlocked(email: string, now: number): boolean {
    return this.recent(email, now).length >= this.maxFailures;
  }

  recordFailure(email: string, now: number): void {
    const list = this.recent(email, now);
    list.push(now);
    this.failures.set(email, list);
  }

  reset(email: string): void {
    this.failures.delete(email);
  }

  private recent(email: string, now: number): number[] {
    const list = (this.failures.get(email) ?? []).filter((t) => now - t < this.windowMs);
    if (list.length === 0) this.failures.delete(email);
    else this.failures.set(email, list);
    return list;
  }
}
