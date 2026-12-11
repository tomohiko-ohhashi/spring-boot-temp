import { describe, expect, it } from "vitest";
import { AUDIT_ACTIONS, actionLabel, dateRange, describeDetails } from "./audit";

describe("audit", () => {
  it("knows every action from the API", () => {
    expect(AUDIT_ACTIONS).toContain("LOGIN_FAILED");
    expect(AUDIT_ACTIONS).toContain("USER_ROLE_CHANGED");
  });

  it("labels actions as words", () => {
    expect(actionLabel("USER_ROLE_CHANGED")).toBe("User role changed");
    expect(actionLabel("LOGIN")).toBe("Login");
  });

  it("describes details, with changes as from → to", () => {
    expect(
      describeDetails({ price: { from: 1200, to: 1500 }, reason: "wrong-password", n: 3 }),
    ).toEqual(["price: 1200 → 1500", "reason: wrong-password", "n: 3"]);
  });

  it("turns a date range into whole days", () => {
    const range = dateRange("2026-12-01", "2026-12-01");
    expect(new Date(range.to!).getTime() - new Date(range.from!).getTime()).toBe(86_400_000);
    expect(dateRange("", "")).toEqual({});
  });
});
