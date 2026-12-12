"use client";

import { useState, type FormEvent } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api/problem";
import { useRequestPasswordReset } from "@/lib/queries";
import { useHydrated } from "@/lib/use-hydrated";
import { useI18n } from "@/i18n/provider";

export function ForgotPasswordForm() {
  const { m } = useI18n();
  const t = m.auth.forgot;
  const hydrated = useHydrated();
  const request = useRequestPasswordReset();
  const [sentTo, setSentTo] = useState<string>();
  const [error, setError] = useState<Error>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const email = String(new FormData(event.currentTarget).get("email"));
    try {
      await request.mutateAsync(email);
      setSentTo(email);
    } catch (e) {
      setError(e instanceof Error ? e : new Error(t.failed));
    }
  }

  if (sentTo) {
    return (
      <Alert>
        <AlertDescription>{t.sent(sentTo)}</AlertDescription>
      </Alert>
    );
  }

  const emailError = error instanceof ApiError ? error.fieldError("email") : undefined;

  return (
    <form method="post" onSubmit={onSubmit} noValidate>
      <FieldGroup>
        {error && !emailError && (
          <Alert variant="destructive">
            <AlertDescription>{error.message}</AlertDescription>
          </Alert>
        )}
        <Field data-invalid={!!emailError}>
          <FieldLabel htmlFor="email">{m.auth.email}</FieldLabel>
          <Input
            id="email"
            name="email"
            type="email"
            autoComplete="username"
            required
            aria-invalid={!!emailError}
          />
          <FieldError>{emailError}</FieldError>
        </Field>
        <Button type="submit" disabled={!hydrated || request.isPending}>
          {request.isPending ? t.sending : t.send}
        </Button>
      </FieldGroup>
    </form>
  );
}
