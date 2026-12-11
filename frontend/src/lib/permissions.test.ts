import { describe, expect, it } from "vitest";
import { adminSections, can } from "./permissions";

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

describe("adminSections", () => {
  it("lists only the admin screens the user may open", () => {
    const admin = { permissions: ["USER_READ", "USER_WRITE", "PRODUCT_WRITE"] as const };
    expect(adminSections(admin).map((s) => s.href)).toEqual(["/admin", "/admin/products"]);
    expect(adminSections({ permissions: ["PRODUCT_WRITE"] as const })[0]?.href).toBe(
      "/admin/products",
    );
    expect(adminSections({ permissions: [] })).toEqual([]);
  });
});
