import { describe, expect, it } from "vitest";
import { needsCsrf, readCookie } from "./csrf";

describe("readCookie", () => {
  it("finds a cookie among others", () => {
    expect(readCookie("XSRF-TOKEN", "a=1; XSRF-TOKEN=abc%3D; b=2")).toBe("abc=");
  });

  it("returns undefined when missing", () => {
    expect(readCookie("XSRF-TOKEN", "a=1")).toBeUndefined();
  });
});

describe("needsCsrf", () => {
  it("is required only for state-changing methods", () => {
    expect(needsCsrf("GET")).toBe(false);
    expect(needsCsrf("post")).toBe(true);
    expect(needsCsrf("DELETE")).toBe(true);
  });
});
