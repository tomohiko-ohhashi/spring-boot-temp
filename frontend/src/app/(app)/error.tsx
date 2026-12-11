"use client";

import { useEffect } from "react";
import { RotateCwIcon, TriangleAlertIcon } from "lucide-react";
import { Button } from "@/components/ui/button";

/**
 * Shown in place of a page under (app) that threw while rendering; the header stays. "Try again"
 * fetches and renders the page once more. Errors from API calls in event handlers do not get here:
 * the forms and toasts show those.
 */
export default function AppError({ error, retry }: { error: unknown; retry: () => void }) {
  useEffect(() => {
    // Send it to your error tracker here.
    console.error(error);
  }, [error]);

  return (
    <div role="alert" className="flex flex-col items-center gap-4 py-16 text-center">
      <TriangleAlertIcon className="size-10 text-muted-foreground" aria-hidden />
      <h1 className="text-xl font-semibold">Something went wrong</h1>
      <p className="max-w-sm text-sm text-muted-foreground">
        This page could not be shown. Trying again often helps; if it does not, come back in a
        little while.
      </p>
      <Button onClick={() => retry()}>
        <RotateCwIcon data-icon="inline-start" />
        Try again
      </Button>
    </div>
  );
}
