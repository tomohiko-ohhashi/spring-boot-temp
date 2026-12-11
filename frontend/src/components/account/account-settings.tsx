"use client";

import { useRouter } from "next/navigation";
import { useId, useState, type FormEvent, type ReactNode } from "react";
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
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Field, FieldDescription, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { PasswordInput } from "@/components/forms/password-input";
import { ApiError } from "@/lib/api/problem";
import {
  type User,
  useChangePassword,
  useDeleteAccount,
  useRequestEmailChange,
  useUpdateProfile,
} from "@/lib/queries";
import { offerToSavePassword } from "@/lib/save-password";
import { DevicesCard } from "./devices-card";

/** The account page: one card per thing the user can change about themselves. */
export function AccountSettings({ user }: { user: User }) {
  return (
    <div className="flex max-w-xl flex-col gap-6">
      <h1 className="text-2xl font-semibold tracking-tight">Account</h1>
      <ProfileCard user={user} />
      <PasswordCard user={user} />
      <DevicesCard />
      <EmailCard user={user} />
      <DeleteCard />
    </div>
  );
}

function ProfileCard({ user }: { user: User }) {
  const update = useUpdateProfile();
  const [error, setError] = useState<Error>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const displayName = String(new FormData(event.currentTarget).get("displayName"));
    try {
      await update.mutateAsync({ displayName });
      toast.success("Name saved.");
    } catch (e) {
      setError(asError(e));
    }
  }

  return (
    <Section title="Profile">
      <form onSubmit={onSubmit} noValidate aria-label="Profile">
        <FieldGroup>
          <GeneralError error={error} />
          <TextField
            name="displayName"
            label="Display name"
            defaultValue={user.displayName}
            autoComplete="name"
            error={error}
          />
          <Button type="submit" className="self-start" disabled={update.isPending}>
            {update.isPending ? "Saving…" : "Save"}
          </Button>
        </FieldGroup>
      </form>
    </Section>
  );
}

function PasswordCard({ user }: { user: User }) {
  const change = useChangePassword();
  const [error, setError] = useState<Error>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const form = event.currentTarget;
    const data = new FormData(form);
    const newPassword = String(data.get("newPassword"));
    try {
      await change.mutateAsync({
        currentPassword: String(data.get("currentPassword")),
        newPassword,
      });
      offerToSavePassword(user.email, newPassword, user.displayName);
      form.reset();
      toast.success("Password changed. Other devices were logged out.");
    } catch (e) {
      setError(asError(e));
    }
  }

  return (
    <Section title="Password" description="Every other device is logged out when you change it.">
      <form onSubmit={onSubmit} noValidate aria-label="Password">
        {/* Tells password managers whose password this is, so they update the saved one. */}
        <input
          type="email"
          name="username"
          autoComplete="username"
          value={user.email}
          readOnly
          hidden
        />
        <FieldGroup>
          <GeneralError error={error} />
          <TextField
            name="currentPassword"
            label="Current password"
            type="password"
            autoComplete="current-password"
            error={error}
          />
          <TextField
            name="newPassword"
            label="New password"
            type="password"
            autoComplete="new-password"
            hint="At least 12 characters."
            error={error}
          />
          <Button type="submit" className="self-start" disabled={change.isPending}>
            {change.isPending ? "Saving…" : "Change password"}
          </Button>
        </FieldGroup>
      </form>
    </Section>
  );
}

function EmailCard({ user }: { user: User }) {
  const request = useRequestEmailChange();
  const [error, setError] = useState<Error>();
  const [sentTo, setSentTo] = useState<string>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const form = event.currentTarget;
    const data = new FormData(form);
    const newEmail = String(data.get("newEmail"));
    try {
      await request.mutateAsync({
        newEmail,
        currentPassword: String(data.get("currentPassword")),
      });
      form.reset();
      setSentTo(newEmail);
    } catch (e) {
      setError(asError(e));
    }
  }

  return (
    <Section
      title="Email address"
      description={`You log in with ${user.email}. It stays in use until you open the link we send to the new address.`}
    >
      <form onSubmit={onSubmit} noValidate aria-label="Email address">
        <FieldGroup>
          {sentTo && (
            <Alert>
              <AlertDescription>
                We sent a link to {sentTo}. Open it to switch; you will then log in again with the
                new address.
              </AlertDescription>
            </Alert>
          )}
          <GeneralError error={error} />
          <TextField
            name="newEmail"
            label="New email address"
            type="email"
            autoComplete="email"
            error={error}
          />
          <TextField
            name="currentPassword"
            label="Current password"
            type="password"
            autoComplete="current-password"
            error={error}
          />
          <Button type="submit" className="self-start" disabled={request.isPending}>
            {request.isPending ? "Sending…" : "Send confirmation link"}
          </Button>
        </FieldGroup>
      </form>
    </Section>
  );
}

function DeleteCard() {
  const router = useRouter();
  const remove = useDeleteAccount();
  const [error, setError] = useState<Error>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const currentPassword = String(new FormData(event.currentTarget).get("currentPassword"));
    try {
      await remove.mutateAsync({ currentPassword });
      toast.success("Your account was deleted.");
      router.replace("/");
    } catch (e) {
      setError(asError(e));
    }
  }

  return (
    <Section
      title="Delete account"
      description="Your notes, cart and account are deleted for good. This cannot be undone."
    >
      <AlertDialog onOpenChange={() => setError(undefined)}>
        <AlertDialogTrigger render={<Button variant="destructive" className="self-start" />}>
          Delete account
        </AlertDialogTrigger>
        <AlertDialogContent>
          <form onSubmit={onSubmit} noValidate className="flex flex-col gap-4">
            <AlertDialogHeader>
              <AlertDialogTitle>Delete your account?</AlertDialogTitle>
              <AlertDialogDescription>
                Everything you saved here is deleted for good. Enter your password to confirm.
              </AlertDialogDescription>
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
              <Button type="submit" variant="destructive" disabled={remove.isPending}>
                {remove.isPending ? "Deleting…" : "Delete for good"}
              </Button>
            </AlertDialogFooter>
          </form>
        </AlertDialogContent>
      </AlertDialog>
    </Section>
  );
}

function Section({
  title,
  description,
  children,
}: {
  title: string;
  description?: string;
  children: ReactNode;
}) {
  return (
    <Card>
      <CardHeader>
        <CardTitle>{title}</CardTitle>
        {description && <CardDescription>{description}</CardDescription>}
      </CardHeader>
      <CardContent className="flex flex-col">{children}</CardContent>
    </Card>
  );
}

/** An input with its label, and the server's message for this field when there is one. */
function TextField({
  name,
  label,
  hint,
  error,
  ...input
}: {
  name: string;
  label: string;
  hint?: string;
  error?: Error;
} & Pick<React.ComponentProps<"input">, "type" | "autoComplete" | "defaultValue">) {
  const id = useId();
  const message = error instanceof ApiError ? error.fieldError(name) : undefined;
  return (
    <Field data-invalid={!!message}>
      <FieldLabel htmlFor={id}>{label}</FieldLabel>
      {input.type === "password" ? (
        <PasswordInput
          id={id}
          name={name}
          required
          aria-invalid={!!message}
          autoComplete={input.autoComplete}
        />
      ) : (
        <Input id={id} name={name} required aria-invalid={!!message} {...input} />
      )}
      {message ? (
        <FieldError>{message}</FieldError>
      ) : (
        hint && <FieldDescription>{hint}</FieldDescription>
      )}
    </Field>
  );
}

/** Errors that do not belong to one field (409, 429, network). */
function GeneralError({ error }: { error?: Error }) {
  if (!error || (error instanceof ApiError && error.problem.errors)) return null;
  return (
    <Alert variant="destructive">
      <AlertDescription>{error.message}</AlertDescription>
    </Alert>
  );
}

function asError(e: unknown): Error {
  return e instanceof Error ? e : new Error("Something went wrong.");
}
