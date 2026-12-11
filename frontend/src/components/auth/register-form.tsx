"use client";

import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field, FieldDescription, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api/problem";
import { useRegister } from "@/lib/queries";
import { offerToSavePassword } from "@/lib/save-password";

export function RegisterForm() {
  const router = useRouter();
  const register = useRegister();
  const [error, setError] = useState<ApiError | Error>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const form = new FormData(event.currentTarget);
    const displayName = String(form.get("displayName"));
    const email = String(form.get("email"));
    const password = String(form.get("password"));
    try {
      await register.mutateAsync({ displayName, email, password });
      offerToSavePassword(email, password, displayName);
      router.replace("/notes");
    } catch (e) {
      setError(e instanceof Error ? e : new Error("Registration failed."));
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
          <Input
            id="password"
            name="password"
            type="password"
            autoComplete="new-password"
            minLength={12}
            required
          />
          <FieldDescription>At least 12 characters.</FieldDescription>
          <FieldError>{fieldError("password")}</FieldError>
        </Field>
        <Button type="submit" disabled={register.isPending}>
          {register.isPending ? "Creating account…" : "Create account"}
        </Button>
      </FieldGroup>
    </form>
  );
}
