"use client";

import { useEffect } from "react";
import { RotateCwIcon, TriangleAlertIcon } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useI18n } from "@/i18n/provider";

/**
 * Shown in place of a page under (app) that threw while rendering; the header stays. "Try again"
 * fetches and renders the page once more. Errors from API calls in event handlers do not get here:
 * the forms and toasts show those.
 */
export default function AppError({ error, retry }: { error: unknown; retry: () => void }) {
  const { m } = useI18n();
  useEffect(() => {
    // Send it to your error tracker here.
    console.error(error);
  }, [error]);

  return (
    <div role="alert" className="flex flex-col items-center gap-4 py-16 text-center">
      <TriangleAlertIcon className="size-10 text-muted-foreground" aria-hidden />
      <h1 className="text-xl font-semibold">{m.shell.errorTitle}</h1>
      <p className="max-w-sm text-sm text-muted-foreground">{m.shell.errorText}</p>
      <Button onClick={() => retry()}>
        <RotateCwIcon data-icon="inline-start" />
        {m.common.tryAgain}
      </Button>
    </div>
  );
}
