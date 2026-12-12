import { describe, expect, it } from "vitest";
import { getMessages } from "./index";

/** Every text of an area as "path → value", e.g. "notes.files.attach". */
function leaves(value: unknown, path = ""): Map<string, unknown> {
  const out = new Map<string, unknown>();
  if (value && typeof value === "object" && !Array.isArray(value)) {
    for (const [key, child] of Object.entries(value)) {
      for (const [p, v] of leaves(child, path ? `${path}.${key}` : key)) out.set(p, v);
    }
  } else {
    out.set(path, value);
  }
  return out;
}

describe("messages", () => {
  const en = leaves(getMessages("en"));
  const ja = leaves(getMessages("ja"));

  // The types already make Japanese match English; lookup tables typed as records
  // (m.admin.audit.actions, ...) may differ, so only check that no text is blank.
  it("has no empty text", () => {
    for (const [path, value] of [...en, ...ja]) {
      if (typeof value === "string") expect(value.trim(), path).not.toBe("");
    }
  });

  it("translates every function the same way round", () => {
    for (const [path, value] of en) {
      if (typeof value === "function") expect(typeof ja.get(path), path).toBe("function");
    }
  });
});
