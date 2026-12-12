import { NextResponse, type NextRequest } from "next/server";
import { LOCALE_COOKIE, isLocale, negotiateLocale } from "@/i18n/config";

/** Pages that need a login: the ones under src/app/[lang]/(app). */
const PROTECTED = ["/notes", "/shop", "/notifications", "/graphql", "/account", "/admin"];

const ONE_YEAR = 60 * 60 * 24 * 365;

/**
 * Runs before every request except Next.js's own files and static files.
 *
 * 1. `/api/*` is forwarded to the Spring Boot backend, so the browser only ever talks to one
 *    origin: cookies stay first-party and no CORS is needed. BACKEND_URL is read at request
 *    time, so the same image works locally (`npm run dev` sets it from ../.env) and on AWS.
 * 2. Pages that need a login redirect to /login when there is no session cookie. This is only
 *    an optimistic check for UX; the backend authorizes every API call.
 * 3. Every page is served in the user's language without showing it in the URL: /notes is
 *    rewritten to app/[lang]/notes, with the language from the `locale` cookie, or else from the
 *    browser's Accept-Language (then remembered in the cookie). Both languages are prerendered.
 *    /ja/notes (a link that names a language) switches to it and redirects to /notes.
 */
export function proxy(request: NextRequest) {
  const { pathname, search } = request.nextUrl;

  if (pathname.startsWith("/api/")) {
    const backend = process.env.BACKEND_URL ?? "http://localhost:8080";
    return NextResponse.rewrite(new URL(pathname + search, backend));
  }

  const [, first, ...rest] = pathname.split("/");
  if (isLocale(first)) {
    const target = new URL(`/${rest.join("/")}${search}`, request.url);
    const response = NextResponse.redirect(target);
    response.cookies.set(LOCALE_COOKIE, first, { path: "/", maxAge: ONE_YEAR, sameSite: "lax" });
    return response;
  }

  if (
    PROTECTED.some((page) => pathname === page || pathname.startsWith(`${page}/`)) &&
    !request.cookies.has("SESSION")
  ) {
    const login = new URL("/login", request.url);
    login.searchParams.set("next", pathname);
    return NextResponse.redirect(login);
  }

  const saved = request.cookies.get(LOCALE_COOKIE)?.value;
  const locale = isLocale(saved) ? saved : negotiateLocale(request.headers.get("accept-language"));
  const target = request.nextUrl.clone();
  target.pathname = `/${locale}${pathname === "/" ? "" : pathname}`;
  const response = NextResponse.rewrite(target);
  if (saved !== locale) {
    response.cookies.set(LOCALE_COOKIE, locale, { path: "/", maxAge: ONE_YEAR, sameSite: "lax" });
  }
  return response;
}

export const config = {
  // Next.js reads this at build time, so it must be literal strings. /api is ApiPaths.API in the
  // backend; the second entry is every page (not Next.js's files, not files with an extension).
  matcher: ["/api/:path*", "/((?!api/|_next/|.*\\..*).*)"],
};
