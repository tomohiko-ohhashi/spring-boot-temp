"use client";

import { MailIcon } from "lucide-react";
import { Alert, AlertAction, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { useResendVerification, type User } from "@/lib/queries";
import { useI18n } from "@/i18n/provider";

/** Shown until the user opens the confirmation link sent when they registered. */
export function VerifyEmailBanner({ user }: { user: User }) {
  const { m } = useI18n();
  const t = m.auth.verify;
  const resend = useResendVerification();
  if (user.emailVerified) return null;

  return (
    <Alert className="mb-6">
      <MailIcon />
      <AlertTitle>{t.bannerTitle}</AlertTitle>
      <AlertDescription>
        {resend.isSuccess
          ? t.bannerResent(user.email)
          : resend.isError
            ? resend.error.message
            : t.bannerSent(user.email)}
      </AlertDescription>
      <AlertAction>
        <Button
          size="sm"
          variant="outline"
          disabled={resend.isPending || resend.isSuccess}
          onClick={() => resend.mutate()}
        >
          {t.sendAgain}
        </Button>
      </AlertAction>
    </Alert>
  );
}
