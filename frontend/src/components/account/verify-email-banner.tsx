"use client";

import { MailIcon } from "lucide-react";
import { Alert, AlertAction, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { useResendVerification, type User } from "@/lib/queries";

/** Shown until the user opens the confirmation link sent when they registered. */
export function VerifyEmailBanner({ user }: { user: User }) {
  const resend = useResendVerification();
  if (user.emailVerified) return null;

  return (
    <Alert className="mb-6">
      <MailIcon />
      <AlertTitle>Confirm your email address</AlertTitle>
      <AlertDescription>
        {resend.isSuccess
          ? `A new link is on its way to ${user.email}.`
          : resend.isError
            ? resend.error.message
            : `We sent a link to ${user.email}. Open it to confirm the address.`}
      </AlertDescription>
      <AlertAction>
        <Button
          size="sm"
          variant="outline"
          disabled={resend.isPending || resend.isSuccess}
          onClick={() => resend.mutate()}
        >
          Send again
        </Button>
      </AlertAction>
    </Alert>
  );
}
