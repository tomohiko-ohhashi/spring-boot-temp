"use client";

import { KeyRoundIcon, Trash2Icon } from "lucide-react";
import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import {
  AlertDialog,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from "@/components/ui/alert-dialog";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { FieldGroup } from "@/components/ui/field";
import { Skeleton } from "@/components/ui/skeleton";
import { isPasskeyCancel, passkeyBlocker } from "@/lib/passkey-support";
import { useAddPasskey, useDeletePasskey, usePasskeys } from "@/lib/queries";
import { describeUserAgent } from "@/lib/user-agent";
import { useHydrated } from "@/lib/use-hydrated";
import { asError, GeneralError, Section, TextField } from "./account-parts";

/** Passkeys: log in with the device's screen lock instead of the password. */
export function PasskeysCard() {
  const { data: passkeys } = usePasskeys();
  const remove = useDeletePasskey();
  const hydrated = useHydrated();
  const blocker = hydrated ? passkeyBlocker() : undefined;

  return (
    <Section
      title="Passkeys"
      description="Log in with your fingerprint, face or screen lock instead of your password. A passkey works only on this site, so it cannot be phished."
    >
      <div className="flex flex-col gap-4">
        {!passkeys ? (
          <Skeleton className="h-10" />
        ) : passkeys.length === 0 ? (
          <p className="text-muted-foreground text-sm">No passkeys yet.</p>
        ) : (
          <ul className="flex flex-col divide-y" aria-label="Passkeys">
            {passkeys.map((passkey) => (
              <li key={passkey.id} className="flex items-center gap-3 py-3 text-sm">
                <KeyRoundIcon className="text-muted-foreground size-5 shrink-0" aria-hidden />
                <div className="flex min-w-0 flex-1 flex-col">
                  <span className="flex items-center gap-2 font-medium">
                    {passkey.label}
                    {passkey.synced && <Badge variant="secondary">Synced</Badge>}
                  </span>
                  <span className="text-muted-foreground truncate">
                    Added {new Date(passkey.createdAt).toLocaleDateString()} · last used{" "}
                    {new Date(passkey.lastUsedAt).toLocaleString()}
                  </span>
                </div>
                <Button
                  variant="ghost"
                  size="icon"
                  aria-label={`Remove ${passkey.label}`}
                  disabled={remove.isPending}
                  onClick={() =>
                    remove.mutate(passkey.id, {
                      onSuccess: () => toast.success(`${passkey.label} was removed.`),
                      onError: (e) => toast.error(e.message),
                    })
                  }
                >
                  <Trash2Icon aria-hidden />
                </Button>
              </li>
            ))}
          </ul>
        )}
        {blocker ? (
          <Alert>
            <AlertDescription>{blocker}</AlertDescription>
          </Alert>
        ) : (
          <AddPasskeyDialog />
        )}
      </div>
    </Section>
  );
}

function AddPasskeyDialog() {
  const add = useAddPasskey();
  const [open, setOpen] = useState(false);
  const [error, setError] = useState<Error>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const data = new FormData(event.currentTarget);
    try {
      const passkey = await add.mutateAsync({
        currentPassword: String(data.get("currentPassword")),
        label: String(data.get("label")),
      });
      toast.success(`${passkey.label} was added.`);
      setOpen(false);
    } catch (e) {
      if (!isPasskeyCancel(e)) setError(asError(e));
    }
  }

  return (
    <AlertDialog
      open={open}
      onOpenChange={(next) => {
        setOpen(next);
        setError(undefined);
      }}
    >
      <AlertDialogTrigger render={<Button variant="outline" className="self-start" />}>
        <KeyRoundIcon aria-hidden />
        Add a passkey
      </AlertDialogTrigger>
      <AlertDialogContent>
        <form onSubmit={onSubmit} noValidate className="flex flex-col gap-4">
          <AlertDialogHeader>
            <AlertDialogTitle>Add a passkey</AlertDialogTitle>
            <AlertDialogDescription>
              Your browser will ask for your fingerprint, face or screen lock.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <FieldGroup>
            <GeneralError error={error} />
            <TextField
              name="label"
              label="Name"
              defaultValue={describeUserAgent(navigator.userAgent)}
              hint="So you can tell your passkeys apart."
              error={error}
            />
            <TextField
              name="currentPassword"
              label="Password"
              type="password"
              autoComplete="current-password"
              error={error}
            />
          </FieldGroup>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <Button type="submit" disabled={add.isPending}>
              {add.isPending ? "Waiting for your passkey…" : "Continue"}
            </Button>
          </AlertDialogFooter>
        </form>
      </AlertDialogContent>
    </AlertDialog>
  );
}
