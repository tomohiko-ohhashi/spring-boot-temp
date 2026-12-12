import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { isLocale, type Locale } from "./config";
import { getMessages, type Messages } from "./messages";

/**
 * The language of a page or layout under app/[lang], with its text. src/proxy.ts only ever
 * rewrites to a supported language, so anything else is a URL typed by hand: 404.
 */
export async function pageI18n(params: Promise<{ lang: string }>) {
  const { lang } = await params;
  if (!isLocale(lang)) notFound();
  const locale: Locale = lang;
  return { locale, m: getMessages(locale) };
}

/**
 * generateMetadata for a page whose title is one message:
 * `export const generateMetadata = titleFrom((m) => m.notes.title);`
 */
export function titleFrom(pick: (m: Messages) => string) {
  return async ({ params }: { params: Promise<{ lang: string }> }): Promise<Metadata> => {
    const { m } = await pageI18n(params);
    return { title: pick(m) };
  };
}
