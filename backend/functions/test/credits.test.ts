import { describe, expect, it } from "vitest";
import {
  Balance,
  FREE_CREDITS,
  PLAN_CREDITS,
  RATE_LIMIT,
  RATE_WINDOW_MS,
  expire,
  newBalance,
  rateLimit,
  refund,
  spend,
  total,
} from "../src/credits";

const NOW = 1_800_000_000_000;
const plan = (sub: number, endsAt: number | null = NOW + 1000): Balance => ({
  free: 0,
  subscription: sub,
  subscriptionEndsAtMs: endsAt,
  planId: "starter",
});

describe("plans", () => {
  it("match the price list", () => {
    expect(PLAN_CREDITS).toEqual({ starter: 100, basic: 300, pro: 700, premium: 1300 });
  });
});

describe("new users", () => {
  it("start with the three free credits", () => {
    expect(newBalance()).toEqual({
      free: FREE_CREDITS,
      subscription: 0,
      subscriptionEndsAtMs: null,
      planId: null,
    });
    expect(FREE_CREDITS).toBe(3);
  });
});

describe("expire", () => {
  it("drops plan credits once the period has ended", () => {
    const b = expire({ ...plan(40, NOW - 1), free: 2 }, NOW);
    expect(b).toEqual({ free: 2, subscription: 0, subscriptionEndsAtMs: null, planId: null });
  });

  it("keeps plan credits while the period is running", () => {
    const b = plan(40, NOW + 1);
    expect(expire(b, NOW)).toBe(b);
  });

  it("never touches free credits", () => {
    expect(expire({ ...newBalance(), subscriptionEndsAtMs: NOW - 5 }, NOW).free).toBe(3);
  });
});

describe("spend", () => {
  it("uses plan credits before free credits", () => {
    const r = spend({ ...plan(5), free: 3 }, NOW)!;
    expect(r.bucket).toBe("subscription");
    expect(r.balance.subscription).toBe(4);
    expect(r.balance.free).toBe(3);
  });

  it("falls back to free credits", () => {
    const r = spend({ ...plan(0), free: 3 }, NOW)!;
    expect(r.bucket).toBe("free");
    expect(total(r.balance)).toBe(2);
  });

  it("refuses when nothing is left", () => {
    expect(spend({ ...plan(0), free: 0 }, NOW)).toBeNull();
  });

  it("can't spend credits from an expired plan", () => {
    expect(spend({ ...plan(50, NOW - 1), free: 0 }, NOW)).toBeNull();
  });

  it("can spend the very last credit", () => {
    const r = spend({ ...newBalance(), free: 1 }, NOW)!;
    expect(total(r.balance)).toBe(0);
  });

  it("does not change the balance it was given", () => {
    const b = { ...plan(5), free: 3 };
    spend(b, NOW);
    expect(b.subscription).toBe(5);
  });
});

describe("refund", () => {
  it("returns a plan credit to the plan", () => {
    expect(refund(plan(4), "subscription").subscription).toBe(5);
  });

  it("returns a free credit to the free pool", () => {
    expect(refund({ ...newBalance(), free: 2 }, "free").free).toBe(3);
  });

  it("puts a plan credit in the free pool if the plan ended meanwhile", () => {
    const ended = expire(plan(0, NOW - 1), NOW);
    const r = refund(ended, "subscription");
    expect(r.subscription).toBe(0);
    expect(r.free).toBe(1);
  });

  it("is the exact inverse of spend", () => {
    const start = { ...plan(7), free: 3 };
    const s = spend(start, NOW)!;
    expect(refund(s.balance, s.bucket)).toEqual(start);
  });
});

describe("rateLimit", () => {
  it("allows requests under the limit and records them", () => {
    const r = rateLimit([], NOW);
    expect(r.ok).toBe(true);
    expect(r.recent).toEqual([NOW]);
  });

  it("blocks once the limit is reached inside the window", () => {
    const recent = Array.from({ length: RATE_LIMIT }, (_, i) => NOW - i * 100);
    expect(rateLimit(recent, NOW).ok).toBe(false);
  });

  it("forgets requests older than the window", () => {
    const old = Array.from({ length: RATE_LIMIT }, () => NOW - RATE_WINDOW_MS - 1);
    const r = rateLimit(old, NOW);
    expect(r.ok).toBe(true);
    expect(r.recent).toEqual([NOW]);
  });
});
