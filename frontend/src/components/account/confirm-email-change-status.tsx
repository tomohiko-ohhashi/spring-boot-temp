"use client";

import Link from "@/components/link";
import { useEffect, useRef } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Skeleton } from "@/components/ui/skeleton";
import { ApiError } from "@/lib/api/problem";
import { useConfirmEmailChange } from "@/lib/queries";
import { useLinkToken } from "@/lib/use-link-token";
import { useI18n } from "@/i18n/provider";

/** Switches to the new address as soon as the page opens; the link itself is the confirmation. */
export function ConfirmEmailChangeStatus() {
  const { m } = useI18n();
  const t = m.auth.emailChange;
  const token = useLinkToken();
  const confirm = useConfirmEmailChange();
  const sent = useRef(false);

  useEffect(() => {
    // Effects run twice in development; the token works only once.
    if (token && !sent.current) {
      sent.current = true;
      confirm.mutate(token);
    }
  }, [token, confirm]);

  if (!token || confirm.isError) {
    return (
      <Alert variant="destructive">
        <AlertDescription>
          {confirm.error instanceof ApiError && confirm.error.type === "conflict"
            ? confirm.error.message
            : t.invalid}{" "}
          {t.askAgain}
        </AlertDescription>
      </Alert>
    );
  }
  if (confirm.isSuccess) {
    return (
      <Alert>
        <AlertDescription>
          {t.done(
            <Link href="/login" className="underline underline-offset-4">
              {m.auth.logIn}
            </Link>,
          )}
        </AlertDescription>
      </Alert>
    );
  }
  return <Skeleton className="h-12" />;
}
