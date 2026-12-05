import { google } from "googleapis";
import { VerifiedPurchase } from "./redeem";

export const PACKAGE_NAME = "com.syot";
export const SUBSCRIPTION_PRODUCT_ID = "siyot_ai";

/** The slice of Google's SubscriptionPurchaseV2 response we read. */
export interface SubscriptionData {
  subscriptionState?: string | null;
  latestOrderId?: string | null;
  lineItems?: Array<{
    productId?: string | null;
    expiryTime?: string | null;
    latestSuccessfulOrderId?: string | null;
    offerDetails?: { basePlanId?: string | null } | null;
  }> | null;
}

/** The purchase can't be turned into credits. [message] is safe to show the user. */
export class VerificationError extends Error {}

/**
 * States that mean "the user has paid for this period". A cancelled
 * subscription still counts until it runs out. On hold, paused and expired do not.
 */
const ENTITLED_STATES = new Set([
  "SUBSCRIPTION_STATE_ACTIVE",
  "SUBSCRIPTION_STATE_IN_GRACE_PERIOD",
  "SUBSCRIPTION_STATE_CANCELED",
]);

/** Pure: checks Google's answer and extracts what redeeming needs. */
export function interpretSubscription(data: SubscriptionData, now: number): VerifiedPurchase {
  const state = data.subscriptionState ?? "";
  if (!ENTITLED_STATES.has(state)) {
    throw new VerificationError("That plan isn't active.");
  }

  const item = (data.lineItems ?? []).find((i) => i.productId === SUBSCRIPTION_PRODUCT_ID);
  if (!item) throw new VerificationError("That purchase isn't a Siyot plan.");

  const planId = item.offerDetails?.basePlanId;
  if (!planId) throw new VerificationError("Couldn't tell which plan this is.");

  const endsAtMs = item.expiryTime ? Date.parse(item.expiryTime) : NaN;
  if (!Number.isFinite(endsAtMs)) throw new VerificationError("Couldn't read the plan's end date.");
  if (endsAtMs <= now) throw new VerificationError("That plan has ended.");

  // The order id changes on every renewal, so it identifies the billing period.
  const periodKey = item.latestSuccessfulOrderId ?? data.latestOrderId;
  if (!periodKey) throw new VerificationError("Couldn't identify this billing period.");

  return { planId, periodKey, endsAtMs };
}

/**
 * Asks Google Play whether [purchaseToken] is a real, paid Siyot subscription.
 * Uses the Cloud Functions service account, which must be invited in the Play
 * Console (Users and permissions) with access to the app's orders.
 */
export async function verifySubscription(
  purchaseToken: string,
  now: number,
): Promise<VerifiedPurchase> {
  const auth = new google.auth.GoogleAuth({
    scopes: ["https://www.googleapis.com/auth/androidpublisher"],
  });
  const publisher = google.androidpublisher({ version: "v3", auth });
  const response = await publisher.purchases.subscriptionsv2.get({
    packageName: PACKAGE_NAME,
    token: purchaseToken,
  });
  return interpretSubscription(response.data as SubscriptionData, now);
}
