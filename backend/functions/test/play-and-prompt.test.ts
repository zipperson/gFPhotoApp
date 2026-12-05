import { describe, expect, it } from "vitest";
import {
  SubscriptionData,
  VerificationError,
  interpretSubscription,
} from "../src/play";
import { InputError, buildPrompt, buildRequest, parseSceneInput } from "../src/prompt";

const NOW = Date.parse("2026-11-11T00:00:00Z");
const FUTURE = "2026-12-11T00:00:00Z";

const sub = (over: Partial<SubscriptionData> = {}, itemOver: object = {}): SubscriptionData => ({
  subscriptionState: "SUBSCRIPTION_STATE_ACTIVE",
  latestOrderId: "GPA.1",
  lineItems: [
    {
      productId: "siyot_ai",
      expiryTime: FUTURE,
      latestSuccessfulOrderId: "GPA.1-0",
      offerDetails: { basePlanId: "basic" },
      ...itemOver,
    },
  ],
  ...over,
});

describe("interpretSubscription", () => {
  it("accepts an active subscription", () => {
    expect(interpretSubscription(sub(), NOW)).toEqual({
      planId: "basic",
      periodKey: "GPA.1-0",
      endsAtMs: Date.parse(FUTURE),
    });
  });

  it("still honours a cancelled plan until it runs out, and a grace period", () => {
    for (const state of ["SUBSCRIPTION_STATE_CANCELED", "SUBSCRIPTION_STATE_IN_GRACE_PERIOD"]) {
      expect(interpretSubscription(sub({ subscriptionState: state }), NOW).planId).toBe("basic");
    }
  });

  it("refuses states that mean not paid", () => {
    for (const state of [
      "SUBSCRIPTION_STATE_EXPIRED",
      "SUBSCRIPTION_STATE_ON_HOLD",
      "SUBSCRIPTION_STATE_PAUSED",
      "SUBSCRIPTION_STATE_PENDING",
      "",
    ]) {
      expect(() => interpretSubscription(sub({ subscriptionState: state }), NOW)).toThrow(
        VerificationError,
      );
    }
  });

  it("refuses a different product", () => {
    expect(() => interpretSubscription(sub({}, { productId: "other" }), NOW)).toThrow(
      VerificationError,
    );
  });

  it("refuses a plan that has already ended", () => {
    expect(() => interpretSubscription(sub({}, { expiryTime: "2026-11-01T00:00:00Z" }), NOW)).toThrow(
      VerificationError,
    );
  });

  it("refuses missing or garbled data", () => {
    expect(() => interpretSubscription(sub({}, { offerDetails: null }), NOW)).toThrow(VerificationError);
    expect(() => interpretSubscription(sub({}, { expiryTime: "soon" }), NOW)).toThrow(VerificationError);
    expect(() => interpretSubscription({}, NOW)).toThrow(VerificationError);
  });

  it("falls back to the latest order id for the period key", () => {
    const out = interpretSubscription(sub({}, { latestSuccessfulOrderId: null }), NOW);
    expect(out.periodKey).toBe("GPA.1");
  });
});

const valid = {
  image: "QUJD",
  styleName: "Aesthetic Full-Body",
  styleTagline: "The TikTok look",
  ruleSummary: "rating FAIR, score 60",
  styleBrief: "Place the subject off-center.",
};

describe("parseSceneInput", () => {
  it("accepts a well-formed request", () => {
    expect(parseSceneInput(valid).image).toBe("QUJD");
    expect(parseSceneInput(valid).groupSize).toBeUndefined();
  });

  it("accepts an empty style brief and a group size", () => {
    expect(parseSceneInput({ ...valid, styleBrief: "", groupSize: 0 }).groupSize).toBe(0);
  });

  it("rejects bad input", () => {
    expect(() => parseSceneInput(null)).toThrow(InputError);
    expect(() => parseSceneInput({ ...valid, image: "" })).toThrow(InputError);
    expect(() => parseSceneInput({ ...valid, image: "not base64!" })).toThrow(InputError);
    expect(() => parseSceneInput({ ...valid, image: "A".repeat(2_000_001) })).toThrow(InputError);
    expect(() => parseSceneInput({ ...valid, styleName: undefined })).toThrow(InputError);
    expect(() => parseSceneInput({ ...valid, ruleSummary: "x".repeat(1001) })).toThrow(InputError);
    expect(() => parseSceneInput({ ...valid, groupSize: -1 })).toThrow(InputError);
    expect(() => parseSceneInput({ ...valid, groupSize: 1.5 })).toThrow(InputError);
    expect(() => parseSceneInput({ ...valid, groupSize: 99 })).toThrow(InputError);
  });
});

describe("prompt", () => {
  it("mentions the style and the rule summary", () => {
    const text = buildPrompt(parseSceneInput(valid));
    expect(text).toContain("Aesthetic Full-Body");
    expect(text).toContain("rating FAIR, score 60");
    expect(text).not.toContain("GROUP PHOTO");
  });

  it("asks for the whole group in group mode", () => {
    const text = buildPrompt(parseSceneInput({ ...valid, groupSize: 4 }));
    expect(text).toContain("GROUP PHOTO of 4 people");
    expect(text).toContain("enclose EVERY person");
  });

  it("uses plain group wording before any face is seen", () => {
    expect(buildPrompt(parseSceneInput({ ...valid, groupSize: 0 }))).toContain("a group of people");
  });

  it("builds a JSON-mode vision request with the image attached", () => {
    const body = buildRequest(parseSceneInput(valid)) as any;
    expect(body.model).toBe("gpt-4o-mini");
    expect(body.response_format.type).toBe("json_object");
    const parts = body.messages[1].content;
    expect(parts[1].image_url.url).toBe("data:image/jpeg;base64,QUJD");
    expect(parts[1].image_url.detail).toBe("low");
  });
});
