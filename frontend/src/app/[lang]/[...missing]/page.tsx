import { notFound } from "next/navigation";

/**
 * Every URL that matches no page. src/proxy.ts rewrites it under /[lang], so without this Next.js
 * would show its plain 404 instead of [lang]/not-found.tsx in the user's language.
 */
// It never renders anything, so there is no static shell to check.
export const instant = false;

export default function Missing() {
  notFound();
}
