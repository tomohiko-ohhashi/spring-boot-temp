import { describe, expect, it } from "vitest";
import { ApiError } from "./problem";
import { fieldErrors, validate } from "./validation";
import { zCreateNoteRequest as zNoteForm, zProductRequest, zRegisterRequest } from "./zod.gen";

describe("fieldErrors", () => {
  it("reports each broken rule of the generated schema per field", () => {
    expect(
      fieldErrors(zRegisterRequest, {
        email: "nope",
        password: "short",
        displayName: "",
        acceptTerms: true,
      }),
    ).toEqual({
      email: "Enter a valid email address.",
      password: "At least 12 characters.",
      displayName: "Required.",
    });
  });

  it("is undefined when the body is fine", () => {
    expect(
      fieldErrors(zRegisterRequest, {
        email: "a@example.com",
        password: "correct-horse-battery",
        displayName: "A",
        acceptTerms: true,
      }),
    ).toBeUndefined();
  });

  it("checks patterns, numbers and lengths", () => {
    expect(
      fieldErrors(zProductRequest, { sku: "mug 1", name: "x".repeat(201), price: Number.NaN }),
    ).toEqual({
      sku: "Invalid format.",
      name: "At most 200 characters.",
      price: "Required.",
    });
    expect(fieldErrors(zNoteForm, { title: "Hi", body: "" })).toBeUndefined();
  });
});

describe("validate", () => {
  it("throws the backend's validation-failed problem", () => {
    let thrown: unknown;
    try {
      validate(zRegisterRequest, { email: "a@example.com", password: "short", displayName: "A" });
    } catch (e) {
      thrown = e;
    }
    expect(thrown).toBeInstanceOf(ApiError);
    const error = thrown as ApiError;
    expect(error.status).toBe(400);
    expect(error.type).toBe("validation-failed");
    expect(error.fieldError("password")).toBe("At least 12 characters.");
  });
});
