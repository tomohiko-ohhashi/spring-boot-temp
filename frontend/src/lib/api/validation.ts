import type { z } from "zod";
import { ApiError, PROBLEM_TYPE_PREFIX } from "./problem";

/**
 * Checks a request body in the browser against the schema generated from the backend's OpenAPI
 * document (`zod.gen.ts`, written by `npm run gen:api`), so the rules live only in the Java
 * annotations. A failure throws the same 400 `validation-failed` problem the backend would send,
 * so forms show it exactly like a server-side error. The backend checks every request anyway.
 */
export function validate(schema: z.ZodType, body: unknown): void {
  const errors = fieldErrors(schema, body);
  if (!errors) return;
  throw new ApiError(400, {
    type: `${PROBLEM_TYPE_PREFIX}validation-failed`,
    title: "Bad Request",
    status: 400,
    detail: "Request validation failed.",
    errors,
  });
}

/** Field name -> reason for every field that breaks the schema; undefined when all is well. */
export function fieldErrors(schema: z.ZodType, body: unknown): Record<string, string> | undefined {
  const result = schema.safeParse(body);
  if (result.success) return undefined;
  const errors: Record<string, string> = {};
  for (const issue of result.error.issues) {
    errors[issue.path.join(".")] ??= describe(issue);
  }
  return errors;
}

/** Short, field-level wording; the field's label already says which field it is. */
function describe(issue: z.core.$ZodIssue): string {
  switch (issue.code) {
    case "invalid_type":
      return "Required.";
    case "too_small":
      if (issue.origin === "string") {
        return Number(issue.minimum) <= 1 ? "Required." : `At least ${issue.minimum} characters.`;
      }
      return `Must be ${issue.minimum} or more.`;
    case "too_big":
      return issue.origin === "string"
        ? `At most ${issue.maximum} characters.`
        : `Must be ${issue.maximum} or less.`;
    case "invalid_format":
      return issue.format === "email" ? "Enter a valid email address." : "Invalid format.";
    default:
      return issue.message;
  }
}
