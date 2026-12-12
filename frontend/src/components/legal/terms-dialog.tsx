"use client";

import Link from "@/components/link";
import { useState } from "react";
import {
  AlertDialog,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { useAcceptTerms, useTerms } from "@/lib/queries";
import { useI18n } from "@/i18n/provider";

/**
 * Asks a logged-in user to agree to the current terms when they have not yet (an account from
 * before the terms existed, or the version changed). It cannot be dismissed: agree or log out.
 */
export function TermsDialog({ loggedIn, onLogOut }: { loggedIn: boolean; onLogOut: () => void }) {
  const { m } = useI18n();
  const { data: terms } = useTerms(loggedIn);
  const accept = useAcceptTerms();
  const [error, setError] = useState<Error>();

  const open = loggedIn && terms !== undefined && !terms.accepted;

  function agree() {
    if (!terms) return;
    setError(undefined);
    accept.mutate(terms.version, { onError: setError });
  }

  return (
    <AlertDialog open={open}>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{m.auth.terms.title}</AlertDialogTitle>
          <AlertDialogDescription>
            {m.auth.terms.text(
              <Link href="/terms" target="_blank" className="underline underline-offset-4">
                {m.legal.terms}
              </Link>,
              <Link href="/privacy" target="_blank" className="underline underline-offset-4">
                {m.legal.privacy}
              </Link>,
              terms?.version ?? "",
            )}
          </AlertDialogDescription>
        </AlertDialogHeader>
        {error && (
          <Alert variant="destructive">
            <AlertDescription>{error.message}</AlertDescription>
          </Alert>
        )}
        <AlertDialogFooter>
          <Button variant="outline" onClick={onLogOut}>
            {m.common.logOut}
          </Button>
          <Button onClick={agree} disabled={accept.isPending}>
            {accept.isPending ? m.common.saving : m.auth.terms.agree}
          </Button>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
