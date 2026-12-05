import { initializeApp } from "firebase-admin/app";
import { DocumentData, getFirestore } from "firebase-admin/firestore";
import * as logger from "firebase-functions/logger";
import { defineSecret } from "firebase-functions/params";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { createHash } from "node:crypto";

import {
  Balance,
  Bucket,
  expire,
  newBalance,
  publicBalance,
  rateLimit,
  refund,
  spend,
} from "./credits";
import { InputError, buildRequest, parseSceneInput } from "./prompt";
import { VerificationError, verifySubscription } from "./play";
import { PurchaseRecord, redeem } from "./redeem";

initializeApp();
const db = getFirestore();

const OPENAI_API_KEY = defineSecret("OPENAI_API_KEY");

/**
 * Shared settings for every callable:
 *  - enforceAppCheck: only the genuine Siyot app (Play Integrity) may call.
 *  - maxInstances: a hard ceiling on how much a flood of traffic can cost you.
 */
const common = {
  region: "asia-southeast1",
  enforceAppCheck: true,
  maxInstances: 20,
} as const;

/** A user's stored state: their balance plus recent request times for rate limiting. */
interface UserDoc extends Balance {
  recent: number[];
  createdAtMs: number;
}

function toUserDoc(data: DocumentData | undefined, now: number): UserDoc {
  if (!data) return { ...newBalance(), recent: [], createdAtMs: now };
  return {
    free: Number(data.free ?? 0),
    subscription: Number(data.subscription ?? 0),
    subscriptionEndsAtMs: data.subscriptionEndsAtMs ?? null,
    planId: data.planId ?? null,
    recent: Array.isArray(data.recent) ? data.recent.map(Number) : [],
    createdAtMs: Number(data.createdAtMs ?? now),
  };
}

function requireUid(auth: { uid: string } | undefined): string {
  if (!auth?.uid) throw new HttpsError("unauthenticated", "Sign-in is required.");
  return auth.uid;
}

const userRef = (uid: string) => db.collection("users").doc(uid);

/** Purchase tokens are long and sensitive; store only a hash of them. */
const purchaseRef = (token: string) =>
  db.collection("purchases").doc(createHash("sha256").update(token).digest("hex"));

// ---------------------------------------------------------------------------

/**
 * Returns the caller's balance. The first call for a new user also creates the
 * account with the free welcome credits.
 */
export const getBalance = onCall(common, async (request) => {
  const uid = requireUid(request.auth);
  const now = Date.now();

  const balance = await db.runTransaction(async (tx) => {
    const snap = await tx.get(userRef(uid));
    const doc = toUserDoc(snap.data(), now);
    const current: UserDoc = { ...doc, ...expire(doc, now) };
    if (!snap.exists || current.subscription !== doc.subscription) {
      tx.set(userRef(uid), current);
    }
    return current;
  });

  return publicBalance(balance);
});

// ---------------------------------------------------------------------------

/**
 * Spends one credit and asks OpenAI for advice. The credit is taken BEFORE the
 * call (so a user can't fire requests faster than the balance updates) and given
 * back if OpenAI fails, so a failed request never costs anything.
 */
export const analyzeScene = onCall(
  { ...common, secrets: [OPENAI_API_KEY], timeoutSeconds: 60, memory: "512MiB" },
  async (request) => {
    const uid = requireUid(request.auth);

    let input;
    try {
      input = parseSceneInput(request.data);
    } catch (e) {
      if (e instanceof InputError) throw new HttpsError("invalid-argument", e.message);
      throw e;
    }

    const now = Date.now();
    const reserved = await db.runTransaction(async (tx) => {
      const snap = await tx.get(userRef(uid));
      const doc = toUserDoc(snap.data(), now);

      const limit = rateLimit(doc.recent, now);
      if (!limit.ok) throw new HttpsError("aborted", "Slow down a little and try again.");

      const spent = spend(doc, now);
      if (!spent) throw new HttpsError("resource-exhausted", "No credits left.");

      tx.set(userRef(uid), { ...doc, ...spent.balance, recent: limit.recent });
      return { bucket: spent.bucket, balance: spent.balance };
    });

    let raw: string;
    try {
      raw = await callOpenAi(input);
    } catch (e) {
      logger.warn("OpenAI request failed; refunding", { uid, error: String(e) });
      await giveBack(uid, reserved.bucket);
      throw new HttpsError("unavailable", "The AI coach is busy. You weren't charged. Try again.");
    }

    return { raw, balance: publicBalance(reserved.balance) };
  },
);

async function giveBack(uid: string, bucket: Bucket): Promise<void> {
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(userRef(uid));
    const doc = toUserDoc(snap.data(), Date.now());
    tx.set(userRef(uid), { ...doc, ...refund(doc, bucket) });
  });
}

async function callOpenAi(input: ReturnType<typeof parseSceneInput>): Promise<string> {
  const response = await fetch("https://api.openai.com/v1/chat/completions", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${OPENAI_API_KEY.value()}`,
    },
    body: JSON.stringify(buildRequest(input)),
    signal: AbortSignal.timeout(45_000),
  });
  const text = await response.text();
  if (!response.ok) {
    // Never log the request (it holds the user's photo); the status and error are enough.
    throw new Error(`OpenAI ${response.status}: ${text.slice(0, 300)}`);
  }

  // Real usage per request, so you can compare it with what you charge.
  try {
    const usage = JSON.parse(text).usage;
    logger.info("openai usage", {
      promptTokens: usage?.prompt_tokens,
      completionTokens: usage?.completion_tokens,
    });
  } catch {
    // Not fatal: the advice itself is what matters.
  }
  return text;
}

// ---------------------------------------------------------------------------

/**
 * Turns a Google Play subscription purchase into credits. The app sends only
 * the purchase token; the plan and its dates come from Google, never from the
 * app. Safe to call repeatedly: credits are granted once per billing period.
 */
export const redeemPurchase = onCall(common, async (request) => {
  const uid = requireUid(request.auth);
  const token = (request.data as { purchaseToken?: unknown } | null)?.purchaseToken;
  if (typeof token !== "string" || token.length < 20 || token.length > 4096) {
    throw new HttpsError("invalid-argument", "Missing purchase token.");
  }

  const now = Date.now();
  let verified;
  try {
    verified = await verifySubscription(token, now);
  } catch (e) {
    if (e instanceof VerificationError) throw new HttpsError("not-found", e.message);
    logger.error("Play verification failed", { error: String(e) });
    throw new HttpsError("unavailable", "Couldn't reach Google Play to check your purchase.");
  }

  const result = await db.runTransaction(async (tx) => {
    const recordRef = purchaseRef(token);
    const [userSnap, recordSnap] = await Promise.all([tx.get(userRef(uid)), tx.get(recordRef)]);
    const record = (recordSnap.data() as PurchaseRecord | undefined) ?? null;

    // Reads must finish before any write, so look up the previous owner now.
    let previousOwnerDoc: UserDoc | null = null;
    if (record && record.uid !== uid) {
      previousOwnerDoc = toUserDoc((await tx.get(userRef(record.uid))).data(), now);
    }

    const user = toUserDoc(userSnap.data(), now);
    const out = redeem({
      uid,
      now,
      user,
      record,
      previousOwner: previousOwnerDoc,
      verified,
    });

    tx.set(userRef(uid), { ...user, ...out.user });
    tx.set(recordRef, out.record);
    if (out.previousOwner && record && previousOwnerDoc) {
      tx.set(userRef(record.uid), { ...previousOwnerDoc, ...out.previousOwner });
    }
    return out;
  });

  logger.info("purchase redeemed", { uid, plan: verified.planId, granted: result.granted });
  return publicBalance(result.user);
});
