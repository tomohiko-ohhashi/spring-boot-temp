"use client";

import { useEffect } from "react";
import { getMessages } from "@/i18n/messages";
import "./globals.css";

const en = getMessages("en");
const ja = getMessages("ja");

/**
 * Last resort when the root layout itself fails. It replaces the whole document, so it brings its
 * own <html> and stays plain (no providers, no theme toggle). It cannot know the user's language,
 * so it says everything in both.
 */
export default function GlobalError({ error, retry }: { error: unknown; retry: () => void }) {
  useEffect(() => {
    console.error(error);
  }, [error]);

  return (
    <html lang="en">
      <body className="grid min-h-dvh place-items-center bg-background px-6 text-foreground antialiased">
        <title>{en.shell.errorTitle}</title>
        <div role="alert" className="flex flex-col items-center gap-4 text-center">
          <h1 className="text-xl font-semibold">{en.shell.errorTitle}</h1>
          <p className="text-sm text-muted-foreground">{en.shell.globalErrorText}</p>
          <p lang="ja" className="text-sm text-muted-foreground">
            {ja.shell.errorTitle}。{ja.shell.globalErrorText}
          </p>
          <button
            type="button"
            onClick={() => retry()}
            className="rounded-lg bg-primary px-4 py-2 text-sm font-medium text-primary-foreground"
          >
            {en.common.tryAgain} / <span lang="ja">{ja.common.tryAgain}</span>
          </button>
        </div>
      </body>
    </html>
  );
}
