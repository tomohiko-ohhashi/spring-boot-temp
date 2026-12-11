"use client";

import Link from "next/link";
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

/**
 * Asks a logged-in user to agree to the current terms when they have not yet (an account from
 * before the terms existed, or the version changed). It cannot be dismissed: agree or log out.
 */
export function TermsDialog({ loggedIn, onLogOut }: { loggedIn: boolean; onLogOut: () => void }) {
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
          <AlertDialogTitle>Please review our terms</AlertDialogTitle>
          <AlertDialogDescription>
            To keep using the app, agree to the{" "}
            <Link href="/terms" target="_blank" className="underline underline-offset-4">
              Terms of Service
            </Link>{" "}
            and the{" "}
            <Link href="/privacy" target="_blank" className="underline underline-offset-4">
              Privacy Policy
            </Link>{" "}
            (version {terms?.version}).
          </AlertDialogDescription>
        </AlertDialogHeader>
        {error && (
          <Alert variant="destructive">
            <AlertDescription>{error.message}</AlertDescription>
          </Alert>
        )}
        <AlertDialogFooter>
          <Button variant="outline" onClick={onLogOut}>
            Log out
          </Button>
          <Button onClick={agree} disabled={accept.isPending}>
            {accept.isPending ? "Saving…" : "I agree"}
          </Button>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
