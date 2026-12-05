/**
 * Credit accounting. Pure functions only (no Firebase), so every rule is unit
 * tested. The server is the source of truth: the app only displays what these
 * functions produce.
 */

/** Given once to every new user, never expires. */
export const FREE_CREDITS = 3;

/** One AI request costs this many credits. */
export const COST_PER_REQUEST = 1;

/**
 * Credits granted per billing period, by Google Play base plan id. These ids and
 * numbers must match the Play Console and the app's `CreditPlan` enum.
 */
export const PLAN_CREDITS: Readonly<Record<string, number>> = {
  starter: 100,
  basic: 300,
  pro: 700,
  premium: 1300,
};

export interface Balance {
  /** One-time welcome credits. Never expire. */
  free: number;
  /** Credits from the current billing period. Zero once the period ends. */
  subscription: number;
  /** When [subscription] expires (epoch ms), or null without a plan. */
  subscriptionEndsAtMs: number | null;
  /** Base plan id of the active plan, or null. */
  planId: string | null;
}

export type Bucket = "subscription" | "free";

export function newBalance(): Balance {
  return { free: FREE_CREDITS, subscription: 0, subscriptionEndsAtMs: null, planId: null };
}

export function total(b: Balance): number {
  return b.free + b.subscription;
}

/** Drops plan credits once their billing period is over (no rollover). */
export function expire(b: Balance, now: number): Balance {
  if (b.subscriptionEndsAtMs !== null && b.subscriptionEndsAtMs <= now) {
    return { ...b, subscription: 0, subscriptionEndsAtMs: null, planId: null };
  }
  return b;
}

/**
 * Spends one request's credits. Plan credits go first because they expire; the
 * free credits are kept for last. Returns null when the user can't afford it.
 */
export function spend(b: Balance, now: number): { balance: Balance; bucket: Bucket } | null {
  const current = expire(b, now);
  if (current.subscription >= COST_PER_REQUEST) {
    return {
      balance: { ...current, subscription: current.subscription - COST_PER_REQUEST },
      bucket: "subscription",
    };
  }
  if (current.free >= COST_PER_REQUEST) {
    return { balance: { ...current, free: current.free - COST_PER_REQUEST }, bucket: "free" };
  }
  return null;
}

/**
 * Gives back a spent credit after a failed request. If the plan period ended in
 * the meantime, the credit goes to the free pool instead so it can't linger on
 * an expired plan.
 */
export function refund(b: Balance, bucket: Bucket): Balance {
  if (bucket === "subscription" && b.subscriptionEndsAtMs !== null) {
    return { ...b, subscription: b.subscription + COST_PER_REQUEST };
  }
  return { ...b, free: b.free + COST_PER_REQUEST };
}

/** What the app is allowed to see. */
export function publicBalance(b: Balance): Balance {
  return {
    free: b.free,
    subscription: b.subscription,
    subscriptionEndsAtMs: b.subscriptionEndsAtMs,
    planId: b.planId,
  };
}

/** Max AI requests per user in [RATE_WINDOW_MS]. Stops a stuck app or script burning credits. */
export const RATE_LIMIT = 10;
export const RATE_WINDOW_MS = 60_000;

/** Records a request time and says whether the user is over the rate limit. */
export function rateLimit(
  recent: readonly number[],
  now: number,
): { ok: boolean; recent: number[] } {
  const inWindow = recent.filter((t) => now - t < RATE_WINDOW_MS);
  if (inWindow.length >= RATE_LIMIT) return { ok: false, recent: inWindow };
  return { ok: true, recent: [...inWindow, now] };
}
