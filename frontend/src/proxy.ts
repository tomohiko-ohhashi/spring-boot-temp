import { NextResponse, type NextRequest } from "next/server";

/**
 * Runs before every matched request.
 *
 * 1. `/api/*` is forwarded to the Spring Boot backend, so the browser only ever talks to one
 *    origin: cookies stay first-party and no CORS is needed. BACKEND_URL is read at request
 *    time, so the same image works locally (`npm run dev` sets it from ../.env) and on AWS.
 * 2. Pages that need a login redirect to /login when there is no session cookie. This is only
 *    an optimistic check for UX; the backend authorizes every API call.
 */
export function proxy(request: NextRequest) {
  const { pathname, search } = request.nextUrl;

  if (pathname.startsWith("/api/")) {
    const backend = process.env.BACKEND_URL ?? "http://localhost:8080";
    return NextResponse.rewrite(new URL(pathname + search, backend));
  }

  if (!request.cookies.has("SESSION")) {
    const login = new URL("/login", request.url);
    login.searchParams.set("next", pathname);
    return NextResponse.redirect(login);
  }

  return NextResponse.next();
}

export const config = {
  matcher: ["/api/:path*", "/notes/:path*", "/admin/:path*"],
};
