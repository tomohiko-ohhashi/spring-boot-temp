import type { z } from "zod";
import { isLocale } from "@/i18n/config";
import { getMessages } from "@/i18n/messages";
import { ApiError, PROBLEM_TYPE_PREFIX } from "./problem";

/**
 * Checks a request body in the browser against the schema generated from the backend's OpenAPI
 * document (`zod.gen.ts`, written by `npm run gen:api`), so the rules live only in the Java
 * annotations. A failure throws the same 400 `validation-failed` problem the backend would send,
 * so forms show it exactly like a server-side error. The backend checks every request anyway.
 * The wording follows the page's language (<html lang>).
 */
export function validate(schema: z.ZodType, body: unknown): void {
  const errors = fieldErrors(schema, body);
  if (!errors) return;
  throw new ApiError(400, {
    type: `${PROBLEM_TYPE_PREFIX}validation-failed`,
    title: "Bad Request",
    status: 400,
    detail: text().failed,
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

/** The validation messages in the page's language (English outside a browser, e.g. in tests). */
function text() {
  const lang = typeof document === "undefined" ? undefined : document.documentElement.lang;
  return getMessages(isLocale(lang) ? lang : "en").validation;
}

/** Short, field-level wording; the field's label already says which field it is. */
function describe(issue: z.core.$ZodIssue): string {
  const t = text();
  switch (issue.code) {
    case "invalid_type":
      return t.required;
    case "too_small":
      if (issue.origin === "string") {
        return Number(issue.minimum) <= 1 ? t.required : t.minLength(Number(issue.minimum));
      }
      return t.min(Number(issue.minimum));
    case "too_big":
      return issue.origin === "string"
        ? t.maxLength(Number(issue.maximum))
        : t.max(Number(issue.maximum));
    case "invalid_format":
      return issue.format === "email" ? t.email : t.format;
    default:
      return issue.message;
  }
}
