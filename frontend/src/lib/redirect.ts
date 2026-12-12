import type { AppHref } from "./routes";

/**
 * Where to go after logging in. Only same-site paths are allowed, so `?next=https://evil.example`
 * cannot turn the login page into an open redirect.
 */
export function safeNextPath(
  next: string | null | undefined,
  fallback: AppHref = "/notes",
): AppHref {
  if (!next || !next.startsWith("/") || next.startsWith("//") || next.startsWith("/\\")) {
    return fallback;
  }
  // Same origin and a path: a page of the app, or the not-found page.
  return next as AppHref;
}
