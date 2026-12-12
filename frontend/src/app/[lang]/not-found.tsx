"use client";

import Link from "@/components/link";
import { buttonVariants } from "@/components/ui/button";
import { LostGhost } from "@/components/layout/lost-ghost";
import { useI18n } from "@/i18n/provider";

/** Any URL that matches no page, and every notFound() call. */
export default function NotFound() {
  const { m } = useI18n();
  const t = m.shell.notFound;
  return (
    <main className="grid min-h-dvh place-items-center px-6 py-16">
      <div className="flex max-w-md flex-col items-center gap-6 text-center">
        <title>{t.title}</title>
        <LostGhost />
        <p className="font-mono text-sm text-muted-foreground">404</p>
        <h1 className="text-3xl font-semibold tracking-tight">{t.heading}</h1>
        <p className="text-muted-foreground">{t.text}</p>
        <div className="flex gap-3">
          <Link href="/" className={buttonVariants()}>
            {t.home}
          </Link>
          <Link href="/notes" className={buttonVariants({ variant: "outline" })}>
            {t.notes}
          </Link>
        </div>
      </div>
    </main>
  );
}
