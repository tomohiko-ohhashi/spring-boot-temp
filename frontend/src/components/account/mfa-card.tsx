"use client";

import { CopyIcon, DownloadIcon, ShieldCheckIcon } from "lucide-react";
import QRCode from "qrcode";
import { useEffect, useState, type FormEvent } from "react";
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
import { Button } from "@/components/ui/button";
import { FieldGroup } from "@/components/ui/field";
import { Skeleton } from "@/components/ui/skeleton";
import {
  useDisableMfa,
  useEnableMfa,
  useMfaStatus,
  useRegenerateBackupCodes,
  useStartMfaSetup,
} from "@/lib/queries";
import { useI18n } from "@/i18n/provider";
import { asError, GeneralError, Section, TextField } from "./account-parts";

type Setup = { secret: string; otpauthUri: string };

/**
 * Two-factor authentication with an authenticator app. Turning it on takes a working code from
 * the app, so nobody is locked out by a half-finished setup; the backup codes are shown once.
 */
export function MfaCard() {
  const { m } = useI18n();
  const t = m.account.mfa;
  const { data: status } = useMfaStatus();
  const [setup, setSetup] = useState<Setup>();
  const [backupCodes, setBackupCodes] = useState<string[]>();

  let body;
  if (backupCodes) {
    body = <BackupCodes codes={backupCodes} onDone={() => setBackupCodes(undefined)} />;
  } else if (!status) {
    body = <Skeleton className="h-9 w-40" />;
  } else if (status.enabled) {
    body = (
      <Enabled
        enabledAt={status.enabledAt}
        backupCodesLeft={status.backupCodesLeft}
        onNewCodes={setBackupCodes}
      />
    );
  } else if (setup) {
    body = (
      <FinishSetup
        setup={setup}
        onCancel={() => setSetup(undefined)}
        onEnabled={(codes) => {
          setSetup(undefined);
          setBackupCodes(codes);
        }}
      />
    );
  } else {
    body = <StartSetup onStarted={setSetup} />;
  }

  return (
    <Section title={t.title} description={t.description}>
      {body}
    </Section>
  );
}

function StartSetup({ onStarted }: { onStarted: (setup: Setup) => void }) {
  const { m } = useI18n();
  const t = m.account.mfa;
  const start = useStartMfaSetup();
  const [error, setError] = useState<Error>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const currentPassword = String(new FormData(event.currentTarget).get("currentPassword"));
    try {
      onStarted(await start.mutateAsync({ currentPassword }));
    } catch (e) {
      setError(asError(e, m.account.somethingWrong));
    }
  }

  return (
    <form onSubmit={onSubmit} noValidate aria-label={t.setUpLabel}>
      <FieldGroup>
        <GeneralError error={error} />
        <TextField
          name="currentPassword"
          label={m.account.currentPassword}
          type="password"
          autoComplete="current-password"
          error={error}
        />
        <Button type="submit" className="self-start" disabled={start.isPending}>
          {start.isPending ? t.starting : t.setUp}
        </Button>
      </FieldGroup>
    </form>
  );
}

function FinishSetup({
  setup,
  onCancel,
  onEnabled,
}: {
  setup: Setup;
  onCancel: () => void;
  onEnabled: (codes: string[]) => void;
}) {
  const { m } = useI18n();
  const t = m.account.mfa;
  const enable = useEnableMfa();
  const [error, setError] = useState<Error>();
  const [qr, setQr] = useState<string>();

  useEffect(() => {
    let current = true;
    QRCode.toDataURL(setup.otpauthUri, { margin: 1, width: 192 }).then((url) => {
      if (current) setQr(url);
    });
    return () => {
      current = false;
    };
  }, [setup.otpauthUri]);

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const code = String(new FormData(event.currentTarget).get("code"));
    try {
      const { codes } = await enable.mutateAsync({ code });
      toast.success(t.turnedOn);
      onEnabled(codes);
    } catch (e) {
      setError(asError(e, m.account.somethingWrong));
    }
  }

  return (
    <form onSubmit={onSubmit} noValidate aria-label={t.finishLabel}>
      <FieldGroup>
        <ol className="text-muted-foreground list-decimal space-y-1 pl-5 text-sm">
          <li>{t.scan}</li>
          <li>{t.enterCode}</li>
        </ol>
        <div className="flex flex-col items-start gap-3 sm:flex-row sm:items-center">
          {qr ? (
            // A data URL made in the browser; next/image has nothing to optimise here.
            // eslint-disable-next-line @next/next/no-img-element
            <img
              src={qr}
              alt={t.qrAlt}
              width={192}
              height={192}
              className="rounded-md border bg-white"
            />
          ) : (
            <Skeleton className="size-48" />
          )}
          <div className="text-sm">
            <p className="text-muted-foreground">{t.cannotScan}</p>
            <code className="font-mono break-all" data-testid="mfa-secret">
              {setup.secret.match(/.{1,4}/g)?.join(" ")}
            </code>
          </div>
        </div>
        <GeneralError error={error} />
        <TextField name="code" label={t.code} autoComplete="one-time-code" error={error} />
        <div className="flex gap-2">
          <Button type="submit" disabled={enable.isPending}>
            {enable.isPending ? t.checking : t.turnOn}
          </Button>
          <Button type="button" variant="ghost" onClick={onCancel}>
            {m.common.cancel}
          </Button>
        </div>
      </FieldGroup>
    </form>
  );
}

function BackupCodes({ codes, onDone }: { codes: string[]; onDone: () => void }) {
  const { m } = useI18n();
  const t = m.account.mfa;
  const text = codes.join("\n") + "\n";

  async function copy() {
    await navigator.clipboard.writeText(text);
    toast.success(t.codesCopied);
  }

  function download() {
    const url = URL.createObjectURL(new Blob([text], { type: "text/plain" }));
    const link = document.createElement("a");
    link.href = url;
    link.download = "backup-codes.txt";
    link.click();
    URL.revokeObjectURL(url);
  }

  return (
    <div className="flex flex-col gap-4">
      <Alert>
        <AlertDescription>{t.saveCodes}</AlertDescription>
      </Alert>
      <ul aria-label={t.backupCodes} className="grid grid-cols-2 gap-2 font-mono text-sm">
        {codes.map((code) => (
          <li key={code} className="bg-muted rounded px-2 py-1">
            {code}
          </li>
        ))}
      </ul>
      <div className="flex flex-wrap gap-2">
        <Button type="button" variant="outline" onClick={copy}>
          <CopyIcon aria-hidden />
          {t.copy}
        </Button>
        <Button type="button" variant="outline" onClick={download}>
          <DownloadIcon aria-hidden />
          {t.download}
        </Button>
        <Button type="button" onClick={onDone}>
          {t.savedThem}
        </Button>
      </div>
    </div>
  );
}

function Enabled({
  enabledAt,
  backupCodesLeft,
  onNewCodes,
}: {
  enabledAt?: string;
  backupCodesLeft: number;
  onNewCodes: (codes: string[]) => void;
}) {
  const { m, format } = useI18n();
  const t = m.account.mfa;
  const regenerate = useRegenerateBackupCodes();
  const disable = useDisableMfa();

  return (
    <div className="flex flex-col gap-4">
      <p className="flex items-center gap-2 text-sm">
        <ShieldCheckIcon aria-hidden className="size-4" />
        {t.status(enabledAt && format.date(enabledAt), backupCodesLeft)}
      </p>
      <div className="flex flex-wrap gap-2">
        <PasswordDialog
          trigger={t.newCodes}
          title={t.newCodesTitle}
          description={t.newCodesText}
          confirm={t.makeNewCodes}
          pending={regenerate.isPending}
          onConfirm={async (currentPassword) => {
            const { codes } = await regenerate.mutateAsync({ currentPassword });
            onNewCodes(codes);
          }}
        />
        <PasswordDialog
          trigger={t.turnOff}
          title={t.turnOffTitle}
          description={t.turnOffText}
          confirm={t.turnOff}
          destructive
          pending={disable.isPending}
          onConfirm={async (currentPassword) => {
            await disable.mutateAsync({ currentPassword });
            toast.success(t.turnedOff);
          }}
        />
      </div>
    </div>
  );
}

/** A button that asks for the password in a dialog before doing something. */
function PasswordDialog({
  trigger,
  title,
  description,
  confirm,
  destructive,
  pending,
  onConfirm,
}: {
  trigger: string;
  title: string;
  description: string;
  confirm: string;
  destructive?: boolean;
  pending: boolean;
  onConfirm: (currentPassword: string) => Promise<void>;
}) {
  const { m } = useI18n();
  const [open, setOpen] = useState(false);
  const [error, setError] = useState<Error>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const currentPassword = String(new FormData(event.currentTarget).get("currentPassword"));
    try {
      await onConfirm(currentPassword);
      setOpen(false);
    } catch (e) {
      setError(asError(e, m.account.somethingWrong));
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
      <AlertDialogTrigger render={<Button variant={destructive ? "destructive" : "outline"} />}>
        {trigger}
      </AlertDialogTrigger>
      <AlertDialogContent>
        <form onSubmit={onSubmit} noValidate className="flex flex-col gap-4">
          <AlertDialogHeader>
            <AlertDialogTitle>{title}</AlertDialogTitle>
            <AlertDialogDescription>{description}</AlertDialogDescription>
          </AlertDialogHeader>
          <FieldGroup>
            <GeneralError error={error} />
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
            <Button
              type="submit"
              variant={destructive ? "destructive" : "default"}
              disabled={pending}
            >
              {confirm}
            </Button>
          </AlertDialogFooter>
        </form>
      </AlertDialogContent>
    </AlertDialog>
  );
}
