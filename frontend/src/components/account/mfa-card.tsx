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
import { asError, GeneralError, Section, TextField } from "./account-parts";

type Setup = { secret: string; otpauthUri: string };

/**
 * Two-factor authentication with an authenticator app. Turning it on takes a working code from
 * the app, so nobody is locked out by a half-finished setup; the backup codes are shown once.
 */
export function MfaCard() {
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
    <Section
      title="Two-factor authentication"
      description="After your password, logging in also asks for a code from an authenticator app such as Google Authenticator or 1Password."
    >
      {body}
    </Section>
  );
}

function StartSetup({ onStarted }: { onStarted: (setup: Setup) => void }) {
  const start = useStartMfaSetup();
  const [error, setError] = useState<Error>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const currentPassword = String(new FormData(event.currentTarget).get("currentPassword"));
    try {
      onStarted(await start.mutateAsync({ currentPassword }));
    } catch (e) {
      setError(asError(e));
    }
  }

  return (
    <form onSubmit={onSubmit} noValidate aria-label="Set up two-factor authentication">
      <FieldGroup>
        <GeneralError error={error} />
        <TextField
          name="currentPassword"
          label="Current password"
          type="password"
          autoComplete="current-password"
          error={error}
        />
        <Button type="submit" className="self-start" disabled={start.isPending}>
          {start.isPending ? "Starting…" : "Set up"}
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
      toast.success("Two-factor authentication is on.");
      onEnabled(codes);
    } catch (e) {
      setError(asError(e));
    }
  }

  return (
    <form onSubmit={onSubmit} noValidate aria-label="Finish two-factor setup">
      <FieldGroup>
        <ol className="text-muted-foreground list-decimal space-y-1 pl-5 text-sm">
          <li>Scan the QR code with your authenticator app.</li>
          <li>Enter the 6-digit code the app shows.</li>
        </ol>
        <div className="flex flex-col items-start gap-3 sm:flex-row sm:items-center">
          {qr ? (
            // A data URL made in the browser; next/image has nothing to optimise here.
            // eslint-disable-next-line @next/next/no-img-element
            <img
              src={qr}
              alt="QR code for your authenticator app"
              width={192}
              height={192}
              className="rounded-md border bg-white"
            />
          ) : (
            <Skeleton className="size-48" />
          )}
          <div className="text-sm">
            <p className="text-muted-foreground">Cannot scan? Enter this key instead:</p>
            <code className="font-mono break-all" data-testid="mfa-secret">
              {setup.secret.match(/.{1,4}/g)?.join(" ")}
            </code>
          </div>
        </div>
        <GeneralError error={error} />
        <TextField
          name="code"
          label="Code from the app"
          autoComplete="one-time-code"
          error={error}
        />
        <div className="flex gap-2">
          <Button type="submit" disabled={enable.isPending}>
            {enable.isPending ? "Checking…" : "Turn on"}
          </Button>
          <Button type="button" variant="ghost" onClick={onCancel}>
            Cancel
          </Button>
        </div>
      </FieldGroup>
    </form>
  );
}

function BackupCodes({ codes, onDone }: { codes: string[]; onDone: () => void }) {
  const text = codes.join("\n") + "\n";

  async function copy() {
    await navigator.clipboard.writeText(text);
    toast.success("Backup codes copied.");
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
        <AlertDescription>
          Save these backup codes somewhere safe. Each one logs you in once if you lose your phone.
          They are not shown again.
        </AlertDescription>
      </Alert>
      <ul aria-label="Backup codes" className="grid grid-cols-2 gap-2 font-mono text-sm">
        {codes.map((code) => (
          <li key={code} className="bg-muted rounded px-2 py-1">
            {code}
          </li>
        ))}
      </ul>
      <div className="flex flex-wrap gap-2">
        <Button type="button" variant="outline" onClick={copy}>
          <CopyIcon aria-hidden />
          Copy
        </Button>
        <Button type="button" variant="outline" onClick={download}>
          <DownloadIcon aria-hidden />
          Download
        </Button>
        <Button type="button" onClick={onDone}>
          I saved them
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
  const regenerate = useRegenerateBackupCodes();
  const disable = useDisableMfa();

  return (
    <div className="flex flex-col gap-4">
      <p className="flex items-center gap-2 text-sm">
        <ShieldCheckIcon aria-hidden className="size-4" />
        On{enabledAt && ` since ${new Date(enabledAt).toLocaleDateString()}`}. {backupCodesLeft}{" "}
        backup {backupCodesLeft === 1 ? "code" : "codes"} left.
      </p>
      <div className="flex flex-wrap gap-2">
        <PasswordDialog
          trigger="New backup codes"
          title="Make new backup codes?"
          description="Your old backup codes stop working. Enter your password to continue."
          confirm="Make new codes"
          pending={regenerate.isPending}
          onConfirm={async (currentPassword) => {
            const { codes } = await regenerate.mutateAsync({ currentPassword });
            onNewCodes(codes);
          }}
        />
        <PasswordDialog
          trigger="Turn off"
          title="Turn off two-factor authentication?"
          description="Logging in will need only your password. Enter it to confirm."
          confirm="Turn off"
          destructive
          pending={disable.isPending}
          onConfirm={async (currentPassword) => {
            await disable.mutateAsync({ currentPassword });
            toast.success("Two-factor authentication is off.");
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
      setError(asError(e));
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
              label="Password"
              type="password"
              autoComplete="current-password"
              error={error}
            />
          </FieldGroup>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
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
