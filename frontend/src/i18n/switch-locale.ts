import { LOCALE_COOKIE, type Locale } from "./config";

const ONE_YEAR = 60 * 60 * 24 * 365;

/**
 * Shows the app in another language: remembers it in the cookie src/proxy.ts reads, then loads
 * the page again (both languages are prerendered, so the HTML itself has to change).
 */
export function switchLocale(locale: Locale) {
  document.cookie = `${LOCALE_COOKIE}=${locale}; path=/; max-age=${ONE_YEAR}; samesite=lax`;
  window.location.reload();
}
