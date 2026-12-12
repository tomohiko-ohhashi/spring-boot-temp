/** The languages the app speaks. Add one here, add its messages file, and list it in index.ts. */
export const locales = ["en", "ja"] as const;

export type Locale = (typeof locales)[number];

export const defaultLocale: Locale = "en";

/**
 * Cookie that holds the chosen language. src/proxy.ts reads it on every page request; the account
 * page sets it (and the user's saved language, users.locale, sets it at login).
 */
export const LOCALE_COOKIE = "locale";

/** Each language's name in itself, for the language picker. */
export const localeNames: Record<Locale, string> = { en: "English", ja: "日本語" };

export function isLocale(value: unknown): value is Locale {
  return typeof value === "string" && (locales as readonly string[]).includes(value);
}

/**
 * The best supported language for an Accept-Language header ("ja,en-US;q=0.9,en;q=0.8"), or the
 * default. Only the primary subtag counts: en-GB and en-US are both "en".
 */
export function negotiateLocale(acceptLanguage: string | null | undefined): Locale {
  const ranked = (acceptLanguage ?? "")
    .split(",")
    .map((part) => {
      const [tag, ...params] = part.trim().split(";");
      const q = params.map((p) => p.trim()).find((p) => p.startsWith("q="));
      return { tag: tag.toLowerCase(), q: q ? Number(q.slice(2)) : 1 };
    })
    .filter(({ tag, q }) => tag && q > 0)
    .sort((a, b) => b.q - a.q);
  for (const { tag } of ranked) {
    const primary = tag.split("-")[0];
    if (isLocale(primary)) return primary;
  }
  return defaultLocale;
}
