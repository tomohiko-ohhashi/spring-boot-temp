/**
 * Where to go after logging in. Only same-site paths are allowed, so `?next=https://evil.example`
 * cannot turn the login page into an open redirect.
 */
export function safeNextPath(next: string | null | undefined, fallback = "/notes"): string {
  if (!next || !next.startsWith("/") || next.startsWith("//") || next.startsWith("/\\")) {
    return fallback;
  }
  return next;
}
