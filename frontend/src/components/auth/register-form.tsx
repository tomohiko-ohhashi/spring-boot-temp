"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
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

export function RegisterForm() {
  const hydrated = useHydrated();
  const router = useRouter();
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
      setError(e instanceof Error ? e : new Error("Registration failed."));
    }
  }

  const fieldError = (name: string) =>
    error instanceof ApiError ? error.fieldError(name) : undefined;
  const generalError = error && !(error instanceof ApiError && error.problem.errors);

  if (settings.data?.signUpOpen === false) {
    return (
      <Alert>
        <AlertDescription>
          Sign-up is closed for now. If you already have an account,{" "}
          <Link href="/login" className="underline underline-offset-4">
            log in
          </Link>
          .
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
          <FieldLabel htmlFor="displayName">Name</FieldLabel>
          <Input id="displayName" name="displayName" autoComplete="name" required />
          <FieldError>{fieldError("displayName")}</FieldError>
        </Field>
        <Field data-invalid={!!fieldError("email")}>
          <FieldLabel htmlFor="email">Email</FieldLabel>
          <Input id="email" name="email" type="email" autoComplete="username" required />
          <FieldError>{fieldError("email")}</FieldError>
        </Field>
        <Field data-invalid={!!fieldError("password")}>
          <FieldLabel htmlFor="password">Password</FieldLabel>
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
            <FieldDescription>At least 12 characters.</FieldDescription>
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
              I agree to the{" "}
              <Link href="/terms" target="_blank" className="underline underline-offset-4">
                Terms of Service
              </Link>{" "}
              and the{" "}
              <Link href="/privacy" target="_blank" className="underline underline-offset-4">
                Privacy Policy
              </Link>
            </span>
          </FieldLabel>
        </Field>
        <FieldError>{fieldError("acceptTerms")}</FieldError>
        <Button type="submit" disabled={!hydrated || register.isPending}>
          {register.isPending ? "Creating account…" : "Create account"}
        </Button>
      </FieldGroup>
    </form>
  );
}
