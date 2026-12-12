import createClient from "openapi-fetch";
import { cookies } from "next/headers";
import { connection } from "next/server";
import { LOCALE_COOKIE } from "@/i18n/config";
import type { paths } from "./schema";

/**
 * Typed API client for Server Components and Route Handlers. It calls the backend directly
 * (BACKEND_URL, the same address src/proxy.ts forwards /api/* to) and passes on the visitor's
 * session cookie, so the backend sees the same user as in the browser.
 *
 * The answer is per request and per user, so this waits for a real request (`connection()`):
 * nothing of it lands in the prerendered static shell. Render the caller inside <Suspense>.
 */
export async function serverApi() {
  await connection();
  const jar = await cookies();
  const session = jar.get("SESSION");
  const locale = jar.get(LOCALE_COOKIE);
  return createClient<paths>({
    baseUrl: process.env.BACKEND_URL ?? "http://localhost:8080",
    headers: {
      ...(session && { cookie: `SESSION=${session.value}` }),
      ...(locale && { "accept-language": locale.value }),
    },
    cache: "no-store",
  });
}
