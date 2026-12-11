"use client";

import Link from "next/link";
import { useEffect, useRef } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Skeleton } from "@/components/ui/skeleton";
import { ApiError } from "@/lib/api/problem";
import { useConfirmEmailChange } from "@/lib/queries";
import { useLinkToken } from "@/lib/use-link-token";

/** Switches to the new address as soon as the page opens; the link itself is the confirmation. */
export function ConfirmEmailChangeStatus() {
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
            : "This link is invalid or has expired."}{" "}
          Log in and ask for a new one on the Account page.
        </AlertDescription>
      </Alert>
    );
  }
  if (confirm.isSuccess) {
    return (
      <Alert>
        <AlertDescription>
          Your email address was changed and every device was logged out.{" "}
          <Link href="/login" className="underline underline-offset-4">
            Log in
          </Link>{" "}
          with the new address.
        </AlertDescription>
      </Alert>
    );
  }
  return <Skeleton className="h-12" />;
}
