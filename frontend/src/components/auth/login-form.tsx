"use client";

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
import { useLogin, usePasskeyLogin, useSocialCode } from "@/lib/queries";
import { isPasskeyCancel, passkeyBlocker } from "@/lib/passkey-support";
import { KeyRoundIcon } from "lucide-react";
import { offerToSavePassword } from "@/lib/save-password";
import { safeNextPath } from "@/lib/redirect";
import { useHydrated } from "@/lib/use-hydrated";
import { useAppRouter } from "@/lib/use-app-router";
import { useI18n } from "@/i18n/provider";
import { SocialButtons } from "./social-buttons";

export function LoginForm() {
  const hydrated = useHydrated();
  const router = useAppRouter();
  const [startOver, setStartOver] = useState(false);
  // After a social login of an account with two-factor authentication (SocialLogin.java).
  const socialStep = hydrated && new URLSearchParams(window.location.search).get("step") === "code";
  if (!socialStep || startOver) return <PasswordLoginForm />;
  return (
    <SocialCodeForm
      onStartOver={() => {
        setStartOver(true);
        router.replace("/login");
      }}
    />
  );
}

function goNext(router: ReturnType<typeof useAppRouter>) {
  const next = new URLSearchParams(window.location.search).get("next");
  router.replace(safeNextPath(next));
}

function PasswordLoginForm() {
  const { m } = useI18n();
  const t = m.auth.login;
  const hydrated = useHydrated();
  const router = useAppRouter();
  const login = useLogin();
  const passkeyLogin = usePasskeyLogin();
  const [error, setError] = useState<Error>();
  // Set once the backend answers mfa-required: the password was right, now the code.
  const [needsCode, setNeedsCode] = useState(false);
  // Sent back from a social login that could not go ahead.
  const socialError = hydrated && new URLSearchParams(window.location.search).get("socialError");

  async function onPasskey() {
    setError(undefined);
    const blocker = passkeyBlocker(m);
    if (blocker) {
      setError(new Error(blocker));
      return;
    }
    try {
      await passkeyLogin.mutateAsync();
      goNext(router);
    } catch (e) {
      if (!isPasskeyCancel(e)) setError(e instanceof Error ? e : new Error(t.failed));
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
      goNext(router);
    } catch (e) {
      if (e instanceof ApiError && e.type === "mfa-required") {
        setNeedsCode(true);
        return;
      }
      setError(e instanceof Error ? e : new Error(t.failed));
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
        {!error && socialError && (
          <Alert variant="destructive">
            <AlertDescription>
              {m.auth.social.errors[socialError] ?? m.auth.social.errors.failed}
            </AlertDescription>
          </Alert>
        )}
        <Field data-invalid={!!fieldError("email")}>
          <FieldLabel htmlFor="email">{m.auth.email}</FieldLabel>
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
          <FieldLabel htmlFor="password">{m.auth.password}</FieldLabel>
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
            <FieldLabel htmlFor="code">{t.code}</FieldLabel>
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
              <FieldDescription>{t.codeHint}</FieldDescription>
            )}
          </Field>
        )}
        <Button type="submit" disabled={!hydrated || login.isPending}>
          {login.isPending ? t.loggingIn : needsCode ? t.verify : t.title}
        </Button>
        <FieldSeparator>{t.or}</FieldSeparator>
        <Button
          type="button"
          variant="outline"
          onClick={onPasskey}
          disabled={!hydrated || passkeyLogin.isPending}
        >
          <KeyRoundIcon aria-hidden />
          {passkeyLogin.isPending ? t.waitingForPasskey : t.passkey}
        </Button>
        <SocialButtons />
      </FieldGroup>
    </form>
  );
}

/** The second step of a social login: the provider vouched for the user, now the code. */
function SocialCodeForm({ onStartOver }: { onStartOver: () => void }) {
  const { m } = useI18n();
  const t = m.auth.login;
  const router = useAppRouter();
  const verify = useSocialCode();
  const [error, setError] = useState<Error>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    try {
      await verify.mutateAsync(String(new FormData(event.currentTarget).get("code")));
      goNext(router);
    } catch (e) {
      setError(e instanceof Error ? e : new Error(t.failed));
    }
  }

  const codeError = error instanceof ApiError ? error.fieldError("code") : undefined;
  const generalError = error && !(error instanceof ApiError && error.problem.errors);

  return (
    <form method="post" onSubmit={onSubmit} noValidate aria-label={m.auth.social.codeTitle}>
      <FieldGroup>
        <FieldDescription>{m.auth.social.codeText}</FieldDescription>
        {generalError && (
          <Alert variant="destructive">
            <AlertDescription>{error.message}</AlertDescription>
          </Alert>
        )}
        <Field data-invalid={!!codeError}>
          <FieldLabel htmlFor="code">{t.code}</FieldLabel>
          <Input
            id="code"
            name="code"
            autoComplete="one-time-code"
            autoFocus
            required
            aria-invalid={!!codeError}
          />
          {codeError ? (
            <FieldError>{codeError}</FieldError>
          ) : (
            <FieldDescription>{t.codeHint}</FieldDescription>
          )}
        </Field>
        <Button type="submit" disabled={verify.isPending}>
          {verify.isPending ? t.loggingIn : t.verify}
        </Button>
        <Button type="button" variant="ghost" onClick={onStartOver}>
          {m.auth.social.startOver}
        </Button>
      </FieldGroup>
    </form>
  );
}
