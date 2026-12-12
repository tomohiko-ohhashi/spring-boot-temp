"use client";

import { createContext, useContext, type ReactNode } from "react";
import type { Locale } from "./config";
import { getMessages, type Messages } from "./messages";

type Formatters = {
  /** "Dec 12, 2026, 9:05 AM" / "2026/12/12 9:05", in the browser's time zone. */
  dateTime: (value: string | Date) => string;
  /** "Dec 12, 2026" / "2026/12/12". */
  date: (value: string | Date) => string;
};

type I18n = { locale: Locale; m: Messages; format: Formatters };

const I18nContext = createContext<I18n | null>(null);

function formatters(locale: Locale): Formatters {
  const dateTime = new Intl.DateTimeFormat(locale, { dateStyle: "medium", timeStyle: "short" });
  const date = new Intl.DateTimeFormat(locale, { dateStyle: "medium" });
  return {
    dateTime: (value) => dateTime.format(new Date(value)),
    date: (value) => date.format(new Date(value)),
  };
}

const cache = new Map<Locale, I18n>();

/** Gives client components the page's language (app/[lang]/layout.tsx puts it at the top). */
export function I18nProvider({ locale, children }: { locale: Locale; children: ReactNode }) {
  let value = cache.get(locale);
  if (!value) {
    value = { locale, m: getMessages(locale), format: formatters(locale) };
    cache.set(locale, value);
  }
  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}

/**
 * The page's language, its text and date formats:
 * `const { m, format } = useI18n(); m.notes.title; format.dateTime(note.updatedAt)`.
 */
export function useI18n(): I18n {
  const value = useContext(I18nContext);
  if (!value) throw new Error("useI18n needs an I18nProvider above it");
  return value;
}
