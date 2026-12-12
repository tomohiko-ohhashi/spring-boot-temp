import Link from "@/components/link";
import type { ReactNode } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import type { Locale } from "@/i18n/config";
import { getMessages } from "@/i18n/messages";

/**
 * Layout for /terms and /privacy. Their text is a sample, in each language: replace it with your
 * own, reviewed by a lawyer. Whenever it changes, change `updated` (YYYY-MM-DD) and TERMS_VERSION
 * on the backend, so every user is asked to agree again.
 */
export function LegalPage({
  locale,
  title,
  updated,
  children,
}: {
  locale: Locale;
  title: string;
  updated: string;
  children: ReactNode;
}) {
  const m = getMessages(locale);
  const date = new Intl.DateTimeFormat(locale, { dateStyle: "long", timeZone: "UTC" }).format(
    new Date(`${updated}T00:00:00Z`),
  );
  return (
    <main className="mx-auto flex max-w-3xl flex-col gap-6 px-6 py-12 text-sm leading-relaxed">
      <Link href="/" className="font-semibold">
        {m.common.appName}
      </Link>
      <header className="flex flex-col gap-1">
        <h1 className="text-3xl font-semibold tracking-tight">{title}</h1>
        <p className="text-muted-foreground">{m.legal.updated(date)}</p>
      </header>
      <Alert>
        <AlertDescription>{m.legal.sample}</AlertDescription>
      </Alert>
      <div className="flex flex-col gap-4 [&_h2]:mt-4 [&_h2]:text-lg [&_h2]:font-semibold [&_ul]:list-disc [&_ul]:pl-6">
        {children}
      </div>
    </main>
  );
}
