import Link from "next/link";
import type { ReactNode } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";

/**
 * Layout for /terms and /privacy. Their text is a sample: replace it with your own, reviewed by a
 * lawyer. Whenever it changes, change `updated` here and TERMS_VERSION on the backend, so every
 * user is asked to agree again.
 */
export function LegalPage({
  title,
  updated,
  children,
}: {
  title: string;
  updated: string;
  children: ReactNode;
}) {
  return (
    <main className="mx-auto flex max-w-3xl flex-col gap-6 px-6 py-12 text-sm leading-relaxed">
      <Link href="/" className="font-semibold">
        App
      </Link>
      <header className="flex flex-col gap-1">
        <h1 className="text-3xl font-semibold tracking-tight">{title}</h1>
        <p className="text-muted-foreground">Last updated {updated}</p>
      </header>
      <Alert>
        <AlertDescription>
          This is sample text that comes with the template. It is not legal advice; replace it
          before you launch.
        </AlertDescription>
      </Alert>
      <div className="flex flex-col gap-4 [&_h2]:mt-4 [&_h2]:text-lg [&_h2]:font-semibold [&_ul]:list-disc [&_ul]:pl-6">
        {children}
      </div>
    </main>
  );
}
