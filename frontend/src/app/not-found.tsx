import type { Metadata } from "next";
import Link from "next/link";
import { buttonVariants } from "@/components/ui/button";
import { LostGhost } from "@/components/layout/lost-ghost";

export const metadata: Metadata = { title: "Page not found" };

/** Any URL that matches no page, and every notFound() call. */
export default function NotFound() {
  return (
    <main className="grid min-h-dvh place-items-center px-6 py-16">
      <div className="flex max-w-md flex-col items-center gap-6 text-center">
        <LostGhost />
        <p className="font-mono text-sm text-muted-foreground">404</p>
        <h1 className="text-3xl font-semibold tracking-tight">This page went for a walk</h1>
        <p className="text-muted-foreground">
          It moved, or it never existed. The ghost has been looking for it too. Poke the ghost if
          you like; it will not mind.
        </p>
        <div className="flex gap-3">
          <Link href="/" className={buttonVariants()}>
            Take me home
          </Link>
          <Link href="/notes" className={buttonVariants({ variant: "outline" })}>
            Open my notes
          </Link>
        </div>
      </div>
    </main>
  );
}
