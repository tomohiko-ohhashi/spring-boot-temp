"use client";

import Link from "next/link";
import { useEffect, useRef } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Skeleton } from "@/components/ui/skeleton";
import { useVerifyEmail } from "@/lib/queries";
import { useLinkToken } from "@/lib/use-link-token";

/** Confirms the address as soon as the page opens; the link itself is the confirmation. */
export function VerifyEmailStatus() {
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
        <AlertDescription>
          This link is invalid or has expired. Log in to send a new one.
        </AlertDescription>
      </Alert>
    );
  }
  if (verify.isSuccess) {
    return (
      <Alert>
        <AlertDescription>
          Your email address is confirmed.{" "}
          <Link href="/notes" className="underline underline-offset-4">
            Continue
          </Link>
        </AlertDescription>
      </Alert>
    );
  }
  return <Skeleton className="h-12" />;
}
