/** RFC 9457 problem details, as returned by the backend for every error. */
export type Problem = {
  title?: string;
  status?: number;
  detail?: string;
  errors?: Record<string, string>;
};

export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly problem: Problem,
  ) {
    super(problem.detail ?? problem.title ?? `Request failed (${status})`);
    this.name = "ApiError";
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
