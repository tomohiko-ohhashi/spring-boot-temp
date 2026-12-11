"use client";

import { useState, type FormEvent } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { useRequestPasswordReset } from "@/lib/queries";

export function ForgotPasswordForm() {
  const request = useRequestPasswordReset();
  const [sentTo, setSentTo] = useState<string>();
  const [error, setError] = useState<string>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const email = String(new FormData(event.currentTarget).get("email"));
    try {
      await request.mutateAsync(email);
      setSentTo(email);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Could not send the link.");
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

  return (
    <form method="post" onSubmit={onSubmit} noValidate>
      <FieldGroup>
        {error && (
          <Alert variant="destructive">
            <AlertDescription>{error}</AlertDescription>
          </Alert>
        )}
        <Field>
          <FieldLabel htmlFor="email">Email</FieldLabel>
          <Input id="email" name="email" type="email" autoComplete="username" required />
        </Field>
        <Button type="submit" disabled={request.isPending}>
          {request.isPending ? "Sending…" : "Send reset link"}
        </Button>
      </FieldGroup>
    </form>
  );
}
