"use client";

import { useState, type FormEvent } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api/problem";
import { useRequestPasswordReset } from "@/lib/queries";
import { useHydrated } from "@/lib/use-hydrated";

export function ForgotPasswordForm() {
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
      setError(e instanceof Error ? e : new Error("Could not send the link."));
    }
  }

  if (sentTo) {
    return (
      <Alert>
        <AlertDescription>
          If {sentTo} has an account, a link to reset the password is on its way. It works once and
          expires in an hour.
        </AlertDescription>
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
          <FieldLabel htmlFor="email">Email</FieldLabel>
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
          {request.isPending ? "Sending…" : "Send reset link"}
        </Button>
      </FieldGroup>
    </form>
  );
}
