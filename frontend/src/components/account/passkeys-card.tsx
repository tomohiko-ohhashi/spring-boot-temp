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
import { useI18n } from "@/i18n/provider";
import { asError, GeneralError, Section, TextField } from "./account-parts";

/** Passkeys: log in with the device's screen lock instead of the password. */
export function PasskeysCard() {
  const { m, format } = useI18n();
  const t = m.account.passkeys;
  const { data: passkeys } = usePasskeys();
  const remove = useDeletePasskey();
  const hydrated = useHydrated();
  const blocker = hydrated ? passkeyBlocker(m) : undefined;

  return (
    <Section title={t.title} description={t.description}>
      <div className="flex flex-col gap-4">
        {!passkeys ? (
          <Skeleton className="h-10" />
        ) : passkeys.length === 0 ? (
          <p className="text-muted-foreground text-sm">{t.none}</p>
        ) : (
          <ul className="flex flex-col divide-y" aria-label={t.title}>
            {passkeys.map((passkey) => (
              <li key={passkey.id} className="flex items-center gap-3 py-3 text-sm">
                <KeyRoundIcon className="text-muted-foreground size-5 shrink-0" aria-hidden />
                <div className="flex min-w-0 flex-1 flex-col">
                  <span className="flex items-center gap-2 font-medium">
                    {passkey.label}
                    {passkey.synced && <Badge variant="secondary">{t.synced}</Badge>}
                  </span>
                  <span className="text-muted-foreground truncate">
                    {t.used(format.date(passkey.createdAt), format.dateTime(passkey.lastUsedAt))}
                  </span>
                </div>
                <Button
                  variant="ghost"
                  size="icon"
                  aria-label={t.remove(passkey.label)}
                  disabled={remove.isPending}
                  onClick={() =>
                    remove.mutate(passkey.id, {
                      onSuccess: () => toast.success(t.removed(passkey.label)),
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
  const { m } = useI18n();
  const t = m.account.passkeys;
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
      toast.success(t.added(passkey.label));
      setOpen(false);
    } catch (e) {
      if (!isPasskeyCancel(e)) setError(asError(e, m.account.somethingWrong));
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
        {t.add}
      </AlertDialogTrigger>
      <AlertDialogContent>
        <form onSubmit={onSubmit} noValidate className="flex flex-col gap-4">
          <AlertDialogHeader>
            <AlertDialogTitle>{t.add}</AlertDialogTitle>
            <AlertDialogDescription>{t.addText}</AlertDialogDescription>
          </AlertDialogHeader>
          <FieldGroup>
            <GeneralError error={error} />
            <TextField
              name="label"
              label={m.auth.name}
              defaultValue={describeUserAgent(navigator.userAgent, m.account.devices)}
              hint={t.labelHint}
              error={error}
            />
            <TextField
              name="currentPassword"
              label={m.auth.password}
              type="password"
              autoComplete="current-password"
              error={error}
            />
          </FieldGroup>
          <AlertDialogFooter>
            <AlertDialogCancel>{m.common.cancel}</AlertDialogCancel>
            <Button type="submit" disabled={add.isPending}>
              {add.isPending ? t.waiting : t.continue}
            </Button>
          </AlertDialogFooter>
        </form>
      </AlertDialogContent>
    </AlertDialog>
  );
}
