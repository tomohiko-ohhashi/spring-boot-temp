import { describe, expect, it } from "vitest";
import { safeNextPath } from "./redirect";

describe("safeNextPath", () => {
  it("keeps same-site paths", () => {
    expect(safeNextPath("/notes?page=2")).toBe("/notes?page=2");
  });

  it.each([null, "", "https://evil.example", "//evil.example", "/\\evil.example", "notes"])(
    "falls back for %s",
    (next) => {
      expect(safeNextPath(next)).toBe("/notes");
    },
  );
});
