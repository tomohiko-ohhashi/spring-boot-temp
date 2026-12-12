"use client";

import Link from "@/components/link";
import { useState, type FormEvent } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field, FieldDescription, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { PasswordInput } from "@/components/forms/password-input";
import { ApiError } from "@/lib/api/problem";
import { useConfirmPasswordReset } from "@/lib/queries";
import { useLinkToken } from "@/lib/use-link-token";
import { useHydrated } from "@/lib/use-hydrated";
import { useI18n } from "@/i18n/provider";

export function ResetPasswordForm() {
  const { m } = useI18n();
  const t = m.auth.reset;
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
          {t.done(
            <Link href="/login" className="underline underline-offset-4">
              {m.auth.logIn}
            </Link>,
          )}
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
      setError(e instanceof Error ? e : new Error(t.failed));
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
          <FieldLabel htmlFor="newPassword">{t.newPassword}</FieldLabel>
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
            <FieldDescription>{m.auth.atLeast12}</FieldDescription>
          )}
        </Field>
        <Field data-invalid={mismatch}>
          <FieldLabel htmlFor="confirmPassword">{t.repeat}</FieldLabel>
          <PasswordInput
            id="confirmPassword"
            name="confirmPassword"
            autoComplete="new-password"
            required
            aria-invalid={mismatch}
          />
          {mismatch && <FieldError>{t.mismatch}</FieldError>}
        </Field>
        <Button type="submit" disabled={!hydrated || reset.isPending}>
          {reset.isPending ? t.saving : t.submit}
        </Button>
      </FieldGroup>
    </form>
  );
}

function InvalidLink() {
  const { m } = useI18n();
  return (
    <Alert variant="destructive">
      <AlertDescription>
        {m.auth.reset.invalid(
          <Link href="/forgot-password" className="underline underline-offset-4">
            {m.auth.reset.askAgain}
          </Link>,
        )}
      </AlertDescription>
    </Alert>
  );
}
