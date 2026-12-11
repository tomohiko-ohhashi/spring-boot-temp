"use client";
import type { Route } from "next";

import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { PasswordInput } from "@/components/forms/password-input";
import { ApiError } from "@/lib/api/problem";
import { useLogin } from "@/lib/queries";
import { offerToSavePassword } from "@/lib/save-password";
import { safeNextPath } from "@/lib/redirect";
import { useHydrated } from "@/lib/use-hydrated";

export function LoginForm() {
  const hydrated = useHydrated();
  const router = useRouter();
  const login = useLogin();
  const [error, setError] = useState<Error>();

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
      setError(e instanceof Error ? e : new Error("Login failed."));
    }
  }

  const fieldError = (name: string) =>
    error instanceof ApiError ? error.fieldError(name) : undefined;
  const generalError = error && !(error instanceof ApiError && error.problem.errors);

  return (
    <form method="post" onSubmit={onSubmit} noValidate>
      <FieldGroup>
        {generalError && (
          <Alert variant="destructive">
            <AlertDescription>{error.message}</AlertDescription>
          </Alert>
        )}
        <Field data-invalid={!!fieldError("email")}>
          <FieldLabel htmlFor="email">Email</FieldLabel>
          <Input
            id="email"
            name="email"
            type="email"
            autoComplete="username"
            required
            aria-invalid={!!fieldError("email")}
          />
          <FieldError>{fieldError("email")}</FieldError>
        </Field>
        <Field data-invalid={!!fieldError("password")}>
          <FieldLabel htmlFor="password">Password</FieldLabel>
          <PasswordInput
            id="password"
            name="password"
            autoComplete="current-password"
            required
            aria-invalid={!!fieldError("password")}
          />
          <FieldError>{fieldError("password")}</FieldError>
        </Field>
        <Button type="submit" disabled={!hydrated || login.isPending}>
          {login.isPending ? "Logging in…" : "Log in"}
        </Button>
      </FieldGroup>
    </form>
  );
}
