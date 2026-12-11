import type { components } from "./schema";

/** RFC 9457 problem details, as returned by the backend for every error. */
export type Problem = Partial<components["schemas"]["Problem"]>;

/** The part after urn:problem-type:, e.g. "not-found". */
export function problemType(problem: Problem): string | undefined {
  return problem.type?.startsWith(PROBLEM_TYPE_PREFIX)
    ? problem.type.slice(PROBLEM_TYPE_PREFIX.length)
    : undefined;
}

export const PROBLEM_TYPE_PREFIX = "urn:problem-type:";

export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly problem: Problem,
  ) {
    super(problem.detail ?? problem.title ?? `Request failed (${status})`);
    this.name = "ApiError";
  }

  /** The problem type without its prefix, e.g. "validation-failed". */
  get type(): string | undefined {
    return problemType(this.problem);
  }

  fieldError(field: string): string | undefined {
    return this.problem.errors?.[field];
  }
}

/** Unwraps an openapi-fetch result, throwing ApiError on failure. */
export function unwrap<T>(result: { data?: T; error?: unknown; response: Response }): T {
  if (!result.response.ok) {
    const problem = (result.error ?? {}) as Problem;
    throw new ApiError(result.response.status, problem);
  }
  return result.data as T;
}
