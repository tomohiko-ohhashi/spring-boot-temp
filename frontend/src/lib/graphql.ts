import { CSRF_HEADER, csrfToken } from "./api/csrf";

/** One entry of a GraphQL response's `errors` list. */
export type GraphQLError = {
  message: string;
  path?: (string | number)[];
  extensions?: { classification?: string };
};

export type GraphQLResponse<T = unknown> = { data?: T | null; errors?: GraphQLError[] };

/**
 * Sends a query to the GraphQL study sample (`POST /api/graphql`).
 *
 * GraphQL over HTTP answers 200 even when the query fails: look at `errors` in the body. Other
 * statuses come from in front of GraphQL (401 not logged in, 403 no CSRF token) and are thrown.
 */
export async function graphql<T = unknown>(
  query: string,
  variables?: Record<string, unknown>,
): Promise<GraphQLResponse<T>> {
  const headers = new Headers({ "Content-Type": "application/json", Accept: "application/json" });
  const token = await csrfToken();
  if (token) headers.set(CSRF_HEADER, token);
  if (document.documentElement.lang) headers.set("Accept-Language", document.documentElement.lang);
  const response = await fetch("/api/graphql", {
    method: "POST",
    credentials: "same-origin",
    headers,
    body: JSON.stringify({ query, variables }),
  });
  if (!response.ok) throw new Error(`HTTP ${response.status}`);
  return (await response.json()) as GraphQLResponse<T>;
}

/** Parses the variables box: empty means none; anything else must be a JSON object. */
export function parseVariables(text: string): Record<string, unknown> | undefined {
  if (!text.trim()) return undefined;
  const value: unknown = JSON.parse(text);
  if (typeof value !== "object" || value === null || Array.isArray(value)) {
    throw new Error('Variables must be a JSON object, like {"q": "tea"}.');
  }
  return value as Record<string, unknown>;
}
