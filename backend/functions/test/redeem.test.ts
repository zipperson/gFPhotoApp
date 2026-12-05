import { describe, expect, it } from "vitest";
import { Balance, newBalance } from "../src/credits";
import { RedeemInput, VerifiedPurchase, redeem } from "../src/redeem";

const NOW = 1_800_000_000_000;
const MONTH = 30 * 24 * 3600 * 1000;

const verified = (over: Partial<VerifiedPurchase> = {}): VerifiedPurchase => ({
  planId: "starter",
  periodKey: "GPA.1111-0",
  endsAtMs: NOW + MONTH,
  ...over,
});

const input = (over: Partial<RedeemInput> = {}): RedeemInput => ({
  uid: "alice",
  now: NOW,
  user: newBalance(),
  record: null,
  previousOwner: null,
  verified: verified(),
  ...over,
});

describe("first redeem", () => {
  it("grants the plan's credits and keeps the free ones", () => {
    const out = redeem(input());
    expect(out.granted).toBe(true);
    expect(out.user.subscription).toBe(100);
    expect(out.user.free).toBe(3);
    expect(out.user.planId).toBe("starter");
    expect(out.user.subscriptionEndsAtMs).toBe(NOW + MONTH);
    expect(out.record).toEqual({ uid: "alice", periodKey: "GPA.1111-0" });
  });

  it("grants each tier its own number of credits", () => {
    const credits = { starter: 100, basic: 300, pro: 700, premium: 1300 };
    for (const [planId, n] of Object.entries(credits)) {
      expect(redeem(input({ verified: verified({ planId }) })).user.subscription).toBe(n);
    }
  });

  it("rejects a plan it doesn't know", () => {
    expect(() => redeem(input({ verified: verified({ planId: "gold" }) }))).toThrow();
  });
});

describe("redeeming the same purchase again", () => {
  const first = redeem(input());

  it("grants nothing the second time", () => {
    const spentSome: Balance = { ...first.user, subscription: 60 };
    const out = redeem(input({ user: spentSome, record: first.record }));
    expect(out.granted).toBe(false);
    expect(out.user.subscription).toBe(60);
  });

  it("can't be used to top up credits by calling repeatedly", () => {
    let user = first.user;
    for (let i = 0; i < 5; i++) {
      user = { ...user, subscription: 0 };
      const out = redeem(input({ user, record: first.record }));
      user = out.user;
    }
    expect(user.subscription).toBe(0);
  });
});

describe("renewal", () => {
  it("replaces the leftover credits with a fresh period's, no rollover", () => {
    const first = redeem(input());
    const later = NOW + MONTH + 1000;
    const out = redeem(
      input({
        now: later,
        user: { ...first.user, subscription: 17 },
        record: first.record,
        verified: verified({ periodKey: "GPA.1111-1", endsAtMs: later + MONTH }),
      }),
    );
    expect(out.granted).toBe(true);
    expect(out.user.subscription).toBe(100);
    expect(out.record.periodKey).toBe("GPA.1111-1");
  });
});

describe("changing plan", () => {
  it("an upgrade starts a new period with the bigger plan's credits", () => {
    const first = redeem(input());
    const out = redeem(
      input({
        user: { ...first.user, subscription: 30 },
        record: first.record,
        verified: verified({ planId: "pro", periodKey: "GPA.2222-0" }),
      }),
    );
    expect(out.user.subscription).toBe(700);
    expect(out.user.planId).toBe("pro");
  });
});

describe("a purchase moving to a new install", () => {
  const owner = redeem(input({ uid: "old" }));
  const prev: Balance = { ...owner.user, subscription: 42 };

  it("carries the remaining credits to the new user, and takes them from the old one", () => {
    const out = redeem(input({ uid: "new", record: owner.record, previousOwner: prev }));
    expect(out.granted).toBe(false);
    expect(out.user.subscription).toBe(42);
    expect(out.user.free).toBe(3);
    expect(out.previousOwner!.subscription).toBe(0);
    expect(out.previousOwner!.planId).toBeNull();
    expect(out.record.uid).toBe("new");
  });

  it("never lets one purchase feed two users", () => {
    const out = redeem(input({ uid: "new", record: owner.record, previousOwner: prev }));
    expect(out.user.subscription + out.previousOwner!.subscription).toBe(42);
  });

  it("a renewal that arrives on the new install grants a fresh period there", () => {
    const out = redeem(
      input({
        uid: "new",
        record: owner.record,
        previousOwner: prev,
        verified: verified({ periodKey: "GPA.1111-1" }),
      }),
    );
    expect(out.granted).toBe(true);
    expect(out.user.subscription).toBe(100);
    expect(out.previousOwner!.subscription).toBe(0);
  });

  it("works when the old user no longer exists", () => {
    const out = redeem(input({ uid: "new", record: owner.record, previousOwner: null }));
    expect(out.user.subscription).toBe(0);
    expect(out.previousOwner).toBeNull();
  });
});

describe("expired leftovers", () => {
  it("an old plan's credits are dropped before a new grant", () => {
    const stale: Balance = {
      free: 1,
      subscription: 9,
      subscriptionEndsAtMs: NOW - 1,
      planId: "basic",
    };
    const out = redeem(input({ user: stale }));
    expect(out.user.subscription).toBe(100);
    expect(out.user.free).toBe(1);
  });
});
