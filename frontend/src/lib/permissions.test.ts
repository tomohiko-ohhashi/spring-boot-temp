import { describe, expect, it } from "vitest";
import { can } from "./permissions";

describe("can", () => {
  it("checks the user's permissions", () => {
    const support = { permissions: ["USER_READ"] as const };
    expect(can(support, "USER_READ")).toBe(true);
    expect(can(support, "USER_WRITE")).toBe(false);
  });

  it("is false without a user", () => {
    expect(can(null, "USER_READ")).toBe(false);
    expect(can(undefined, "USER_READ")).toBe(false);
  });
});
