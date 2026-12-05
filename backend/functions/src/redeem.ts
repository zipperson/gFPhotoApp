import { Balance, PLAN_CREDITS, expire } from "./credits";

/** A subscription purchase Google Play has confirmed. */
export interface VerifiedPurchase {
  /** Base plan id: starter, basic, pro or premium. */
  planId: string;
  /** Changes with every renewal (the latest order id). Credits are granted once per key. */
  periodKey: string;
  /** End of the paid period, epoch ms. */
  endsAtMs: number;
}

/** Which user a purchase token belongs to, and the last period we granted credits for. */
export interface PurchaseRecord {
  uid: string;
  periodKey: string;
}

export interface RedeemInput {
  uid: string;
  now: number;
  user: Balance;
  /** The stored record for this purchase token, or null the first time we see it. */
  record: PurchaseRecord | null;
  /** The balance of the user the record points to, when that is someone else. */
  previousOwner: Balance | null;
  verified: VerifiedPurchase;
}

export interface RedeemOutput {
  user: Balance;
  record: PurchaseRecord;
  /** The previous owner's updated balance (their plan credits move away), or null. */
  previousOwner: Balance | null;
  /** True when a fresh period's credits were added. */
  granted: boolean;
}

/**
 * Decides what redeeming a verified purchase does. Safe to call any number of
 * times with the same purchase: credits are granted once per billing period.
 *
 * A purchase belongs to one person at a time. If the same Google account signs
 * in on a new install (a new anonymous user), the plan moves to the new user,
 * along with whatever plan credits were left, and the old user loses them. That
 * restores a real customer without letting one subscription feed two users.
 */
export function redeem(input: RedeemInput): RedeemOutput {
  const { uid, now, record, verified } = input;
  const planCredits = PLAN_CREDITS[verified.planId];
  if (planCredits === undefined) {
    throw new Error(`Unknown plan: ${verified.planId}`);
  }

  const base = expire(input.user, now);
  const newRecord: PurchaseRecord = { uid, periodKey: verified.periodKey };

  const withPlan = (subscription: number): Balance => ({
    ...base,
    subscription,
    subscriptionEndsAtMs: verified.endsAtMs,
    planId: verified.planId,
  });

  // First time we see this purchase.
  if (record === null) {
    return { user: withPlan(planCredits), record: newRecord, previousOwner: null, granted: true };
  }

  const samePeriod = record.periodKey === verified.periodKey;

  // Same person.
  if (record.uid === uid) {
    return samePeriod
      ? { user: withPlan(base.subscription), record: newRecord, previousOwner: null, granted: false }
      : { user: withPlan(planCredits), record: newRecord, previousOwner: null, granted: true };
  }

  // The purchase moves to a different user.
  const prev = input.previousOwner ? expire(input.previousOwner, now) : null;
  const stripped: Balance | null = prev
    ? { ...prev, subscription: 0, subscriptionEndsAtMs: null, planId: null }
    : null;

  if (samePeriod) {
    const carried = prev ? prev.subscription : 0;
    return { user: withPlan(carried), record: newRecord, previousOwner: stripped, granted: false };
  }
  return { user: withPlan(planCredits), record: newRecord, previousOwner: stripped, granted: true };
}
