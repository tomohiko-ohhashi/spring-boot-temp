"use client";

import { useEffect } from "react";
import "./globals.css";

/**
 * Last resort when the root layout itself fails. It replaces the whole document, so it brings its
 * own <html> and stays plain (no providers, no theme toggle).
 */
export default function GlobalError({ error, retry }: { error: unknown; retry: () => void }) {
  useEffect(() => {
    console.error(error);
  }, [error]);

  return (
    <html lang="en">
      <body className="grid min-h-dvh place-items-center bg-background px-6 text-foreground antialiased">
        <title>Something went wrong</title>
        <div role="alert" className="flex flex-col items-center gap-4 text-center">
          <h1 className="text-xl font-semibold">Something went wrong</h1>
          <p className="text-sm text-muted-foreground">
            The app could not start. Please try again.
          </p>
          <button
            type="button"
            onClick={() => retry()}
            className="rounded-lg bg-primary px-4 py-2 text-sm font-medium text-primary-foreground"
          >
            Try again
          </button>
        </div>
      </body>
    </html>
  );
}
