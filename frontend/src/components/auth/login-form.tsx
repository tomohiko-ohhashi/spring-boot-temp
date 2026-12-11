"use client";
import type { Route } from "next";

import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import {
  Field,
  FieldDescription,
  FieldError,
  FieldGroup,
  FieldLabel,
  FieldSeparator,
} from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { PasswordInput } from "@/components/forms/password-input";
import { ApiError } from "@/lib/api/problem";
import { useLogin, usePasskeyLogin } from "@/lib/queries";
import { isPasskeyCancel, passkeyBlocker } from "@/lib/passkey-support";
import { KeyRoundIcon } from "lucide-react";
import { offerToSavePassword } from "@/lib/save-password";
import { safeNextPath } from "@/lib/redirect";
import { useHydrated } from "@/lib/use-hydrated";

export function LoginForm() {
  const hydrated = useHydrated();
  const router = useRouter();
  const login = useLogin();
  const passkeyLogin = usePasskeyLogin();
  const [error, setError] = useState<Error>();
  // Set once the backend answers mfa-required: the password was right, now the code.
  const [needsCode, setNeedsCode] = useState(false);

  function goNext() {
    const next = new URLSearchParams(window.location.search).get("next");
    router.replace(safeNextPath(next) as Route);
  }

  async function onPasskey() {
    setError(undefined);
    const blocker = passkeyBlocker();
    if (blocker) {
      setError(new Error(blocker));
      return;
    }
    try {
      await passkeyLogin.mutateAsync();
      goNext();
    } catch (e) {
      if (!isPasskeyCancel(e)) setError(e instanceof Error ? e : new Error("Login failed."));
    }
  }

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const form = new FormData(event.currentTarget);
    const email = String(form.get("email"));
    const password = String(form.get("password"));
    const code = needsCode ? String(form.get("code")) : undefined;
    try {
      await login.mutateAsync({ email, password, code });
      offerToSavePassword(email, password);
      goNext();
    } catch (e) {
      if (e instanceof ApiError && e.type === "mfa-required") {
        setNeedsCode(true);
        return;
      }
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
        {needsCode && (
          <Field data-invalid={!!fieldError("code")}>
            <FieldLabel htmlFor="code">Authentication code</FieldLabel>
            <Input
              id="code"
              name="code"
              autoComplete="one-time-code"
              autoFocus
              required
              aria-invalid={!!fieldError("code")}
            />
            {fieldError("code") ? (
              <FieldError>{fieldError("code")}</FieldError>
            ) : (
              <FieldDescription>
                The 6-digit code from your authenticator app, or one of your backup codes.
              </FieldDescription>
            )}
          </Field>
        )}
        <Button type="submit" disabled={!hydrated || login.isPending}>
          {login.isPending ? "Logging in…" : needsCode ? "Verify" : "Log in"}
        </Button>
        <FieldSeparator>or</FieldSeparator>
        <Button
          type="button"
          variant="outline"
          onClick={onPasskey}
          disabled={!hydrated || passkeyLogin.isPending}
        >
          <KeyRoundIcon aria-hidden />
          {passkeyLogin.isPending ? "Waiting for your passkey…" : "Log in with a passkey"}
        </Button>
      </FieldGroup>
    </form>
  );
}
