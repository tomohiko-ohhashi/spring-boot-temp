/** CSRF double-submit: Spring sets the XSRF-TOKEN cookie, we echo it in X-XSRF-TOKEN. */
export const CSRF_COOKIE = "XSRF-TOKEN";
export const CSRF_HEADER = "X-XSRF-TOKEN";

const SAFE_METHODS = new Set(["GET", "HEAD", "OPTIONS", "TRACE"]);

export function needsCsrf(method: string): boolean {
  return !SAFE_METHODS.has(method.toUpperCase());
}

export function readCookie(name: string, cookieString: string): string | undefined {
  for (const part of cookieString.split(";")) {
    const [key, ...value] = part.trim().split("=");
    if (key === name) return decodeURIComponent(value.join("="));
  }
  return undefined;
}

/** Returns the current token, asking the backend for one first if the cookie is missing. */
export async function csrfToken(): Promise<string | undefined> {
  const existing = readCookie(CSRF_COOKIE, document.cookie);
  if (existing) return existing;
  await fetch("/api/auth/csrf", { credentials: "same-origin" });
  return readCookie(CSRF_COOKIE, document.cookie);
}
