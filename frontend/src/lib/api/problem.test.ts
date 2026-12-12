import { describe, expect, it } from "vitest";
import { ApiError, problemType } from "./problem";

describe("problemType", () => {
  it("strips the urn prefix", () => {
    expect(problemType({ type: "urn:problem-type:not-found" })).toBe("not-found");
  });

  it("ignores other types", () => {
    expect(problemType({ type: "about:blank" })).toBeUndefined();
    expect(problemType({})).toBeUndefined();
  });
});

describe("ApiError", () => {
  it("exposes the type and field errors", () => {
    const error = new ApiError(400, {
      type: "urn:problem-type:validation-failed",
      detail: "Request validation failed.",
      errors: { title: "must not be blank" },
    });
    expect(error.type).toBe("validation-failed");
    expect(error.fieldError("title")).toBe("must not be blank");
    expect(error.message).toBe("Request validation failed.");
  });
});
