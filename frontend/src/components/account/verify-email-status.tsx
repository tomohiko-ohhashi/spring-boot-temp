"use client";

import Link from "@/components/link";
import { useEffect, useRef } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Skeleton } from "@/components/ui/skeleton";
import { useVerifyEmail } from "@/lib/queries";
import { useLinkToken } from "@/lib/use-link-token";
import { useI18n } from "@/i18n/provider";

/** Confirms the address as soon as the page opens; the link itself is the confirmation. */
export function VerifyEmailStatus() {
  const { m } = useI18n();
  const token = useLinkToken();
  const verify = useVerifyEmail();
  const sent = useRef(false);

  useEffect(() => {
    // Effects run twice in development; the token works only once.
    if (token && !sent.current) {
      sent.current = true;
      verify.mutate(token);
    }
  }, [token, verify]);

  if (!token || verify.isError) {
    return (
      <Alert variant="destructive">
        <AlertDescription>{m.auth.verify.invalid}</AlertDescription>
      </Alert>
    );
  }
  if (verify.isSuccess) {
    return (
      <Alert>
        <AlertDescription>
          {m.auth.verify.done(
            <Link href="/notes" className="underline underline-offset-4">
              {m.auth.verify.continue}
            </Link>,
          )}
        </AlertDescription>
      </Alert>
    );
  }
  return <Skeleton className="h-12" />;
}
