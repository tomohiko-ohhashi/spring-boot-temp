"use client";
import type { Route } from "next";

import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { useLogin } from "@/lib/queries";
import { offerToSavePassword } from "@/lib/save-password";
import { safeNextPath } from "@/lib/redirect";

export function LoginForm() {
  const router = useRouter();
  const login = useLogin();
  const [error, setError] = useState<string>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const form = new FormData(event.currentTarget);
    const email = String(form.get("email"));
    const password = String(form.get("password"));
    try {
      await login.mutateAsync({ email, password });
      offerToSavePassword(email, password);
      const next = new URLSearchParams(window.location.search).get("next");
      router.replace(safeNextPath(next) as Route);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Login failed.");
    }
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
        <Field>
          <FieldLabel htmlFor="password">Password</FieldLabel>
          <Input
            id="password"
            name="password"
            type="password"
            autoComplete="current-password"
            required
          />
        </Field>
        <Button type="submit" disabled={login.isPending}>
          {login.isPending ? "Logging in…" : "Log in"}
        </Button>
      </FieldGroup>
    </form>
  );
}
