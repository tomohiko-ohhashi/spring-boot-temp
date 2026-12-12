"use client";

import Link from "@/components/link";
import { useState, type FormEvent } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { Field, FieldDescription, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { PasswordInput } from "@/components/forms/password-input";
import { ApiError } from "@/lib/api/problem";
import { usePublicSettings, useRegister } from "@/lib/queries";
import { offerToSavePassword } from "@/lib/save-password";
import { useHydrated } from "@/lib/use-hydrated";
import { useAppRouter } from "@/lib/use-app-router";
import { useI18n } from "@/i18n/provider";
import { SocialButtons } from "./social-buttons";

export function RegisterForm() {
  const { m } = useI18n();
  const t = m.auth.register;
  const hydrated = useHydrated();
  const router = useAppRouter();
  const register = useRegister();
  const [error, setError] = useState<ApiError | Error>();
  const [acceptTerms, setAcceptTerms] = useState(false);
  const settings = usePublicSettings();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const form = new FormData(event.currentTarget);
    const displayName = String(form.get("displayName"));
    const email = String(form.get("email"));
    const password = String(form.get("password"));
    try {
      await register.mutateAsync({ displayName, email, password, acceptTerms });
      offerToSavePassword(email, password, displayName);
      router.replace("/notes");
    } catch (e) {
      setError(e instanceof Error ? e : new Error(t.failed));
    }
  }

  const fieldError = (name: string) =>
    error instanceof ApiError ? error.fieldError(name) : undefined;
  const generalError = error && !(error instanceof ApiError && error.problem.errors);

  if (settings.data?.signUpOpen === false) {
    return (
      <Alert>
        <AlertDescription>
          {t.closed(
            <Link href="/login" className="underline underline-offset-4">
              {t.closedLogIn}
            </Link>,
          )}
        </AlertDescription>
      </Alert>
    );
  }

  return (
    <form method="post" onSubmit={onSubmit} noValidate>
      <FieldGroup>
        {generalError && (
          <Alert variant="destructive">
            <AlertDescription>{error.message}</AlertDescription>
          </Alert>
        )}
        <Field data-invalid={!!fieldError("displayName")}>
          <FieldLabel htmlFor="displayName">{m.auth.name}</FieldLabel>
          <Input id="displayName" name="displayName" autoComplete="name" required />
          <FieldError>{fieldError("displayName")}</FieldError>
        </Field>
        <Field data-invalid={!!fieldError("email")}>
          <FieldLabel htmlFor="email">{m.auth.email}</FieldLabel>
          <Input id="email" name="email" type="email" autoComplete="username" required />
          <FieldError>{fieldError("email")}</FieldError>
        </Field>
        <Field data-invalid={!!fieldError("password")}>
          <FieldLabel htmlFor="password">{m.auth.password}</FieldLabel>
          <PasswordInput
            id="password"
            name="password"
            autoComplete="new-password"
            minLength={12}
            required
          />
          {fieldError("password") ? (
            <FieldError>{fieldError("password")}</FieldError>
          ) : (
            <FieldDescription>{m.auth.atLeast12}</FieldDescription>
          )}
        </Field>
        <Field orientation="horizontal" data-invalid={!!fieldError("acceptTerms")}>
          <Checkbox
            id="acceptTerms"
            checked={acceptTerms}
            onCheckedChange={setAcceptTerms}
            aria-invalid={!!fieldError("acceptTerms")}
          />
          <FieldLabel htmlFor="acceptTerms" className="font-normal">
            <span>
              {t.agree(
                <Link href="/terms" target="_blank" className="underline underline-offset-4">
                  {m.legal.terms}
                </Link>,
                <Link href="/privacy" target="_blank" className="underline underline-offset-4">
                  {m.legal.privacy}
                </Link>,
              )}
            </span>
          </FieldLabel>
        </Field>
        <FieldError>{fieldError("acceptTerms")}</FieldError>
        <Button type="submit" disabled={!hydrated || register.isPending}>
          {register.isPending ? t.creating : t.create}
        </Button>
        {/* A first social login makes the account; the terms are asked right after. */}
        <SocialButtons />
      </FieldGroup>
    </form>
  );
}
