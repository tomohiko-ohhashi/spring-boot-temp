"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field, FieldDescription, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { PasswordInput } from "@/components/forms/password-input";
import { ApiError } from "@/lib/api/problem";
import { useConfirmPasswordReset } from "@/lib/queries";
import { useLinkToken } from "@/lib/use-link-token";
import { useHydrated } from "@/lib/use-hydrated";

export function ResetPasswordForm() {
  const hydrated = useHydrated();
  const token = useLinkToken();
  const reset = useConfirmPasswordReset();
  const [error, setError] = useState<ApiError | Error>();
  const [mismatch, setMismatch] = useState(false);

  if (!token) {
    return <InvalidLink />;
  }
  if (reset.isSuccess) {
    return (
      <Alert>
        <AlertDescription>
          Your password was changed and every device was logged out.{" "}
          <Link href="/login" className="underline underline-offset-4">
            Log in
          </Link>{" "}
          with the new one.
        </AlertDescription>
      </Alert>
    );
  }
  if (error instanceof ApiError && error.status === 400 && !error.problem.errors) {
    return <InvalidLink />;
  }

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const form = new FormData(event.currentTarget);
    const newPassword = String(form.get("newPassword"));
    setMismatch(newPassword !== String(form.get("confirmPassword")));
    if (newPassword !== String(form.get("confirmPassword"))) return;
    try {
      await reset.mutateAsync({ token: token!, newPassword });
    } catch (e) {
      setError(e instanceof Error ? e : new Error("Could not change the password."));
    }
  }

  const passwordError = error instanceof ApiError ? error.fieldError("newPassword") : undefined;
  const generalError = error && !(error instanceof ApiError && error.problem.errors);

  return (
    <form method="post" onSubmit={onSubmit} noValidate>
      <FieldGroup>
        {generalError && (
          <Alert variant="destructive">
            <AlertDescription>{error.message}</AlertDescription>
          </Alert>
        )}
        <Field data-invalid={!!passwordError}>
          <FieldLabel htmlFor="newPassword">New password</FieldLabel>
          <PasswordInput
            id="newPassword"
            name="newPassword"
            autoComplete="new-password"
            minLength={12}
            required
            aria-invalid={!!passwordError}
          />
          {passwordError ? (
            <FieldError>{passwordError}</FieldError>
          ) : (
            <FieldDescription>At least 12 characters.</FieldDescription>
          )}
        </Field>
        <Field data-invalid={mismatch}>
          <FieldLabel htmlFor="confirmPassword">Repeat the new password</FieldLabel>
          <PasswordInput
            id="confirmPassword"
            name="confirmPassword"
            autoComplete="new-password"
            required
            aria-invalid={mismatch}
          />
          {mismatch && <FieldError>The passwords do not match.</FieldError>}
        </Field>
        <Button type="submit" disabled={!hydrated || reset.isPending}>
          {reset.isPending ? "Saving…" : "Set new password"}
        </Button>
      </FieldGroup>
    </form>
  );
}

function InvalidLink() {
  return (
    <Alert variant="destructive">
      <AlertDescription>
        This link is invalid or has expired.{" "}
        <Link href="/forgot-password" className="underline underline-offset-4">
          Ask for a new one
        </Link>
        .
      </AlertDescription>
    </Alert>
  );
}
