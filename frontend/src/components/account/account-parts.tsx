"use client";

import { useId, type ReactNode } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Field, FieldDescription, FieldError, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { PasswordInput } from "@/components/forms/password-input";
import { ApiError } from "@/lib/api/problem";

/** Building blocks shared by the cards of the account page. */

export function Section({
  title,
  description,
  children,
}: {
  title: string;
  description?: string;
  children: ReactNode;
}) {
  return (
    <Card>
      <CardHeader>
        <CardTitle>{title}</CardTitle>
        {description && <CardDescription>{description}</CardDescription>}
      </CardHeader>
      <CardContent className="flex flex-col">{children}</CardContent>
    </Card>
  );
}

/** An input with its label, and the server's message for this field when there is one. */
export function TextField({
  name,
  label,
  hint,
  error,
  ...input
}: {
  name: string;
  label: string;
  hint?: string;
  error?: Error;
} & Pick<React.ComponentProps<"input">, "type" | "autoComplete" | "defaultValue">) {
  const id = useId();
  const message = error instanceof ApiError ? error.fieldError(name) : undefined;
  return (
    <Field data-invalid={!!message}>
      <FieldLabel htmlFor={id}>{label}</FieldLabel>
      {input.type === "password" ? (
        <PasswordInput
          id={id}
          name={name}
          required
          aria-invalid={!!message}
          autoComplete={input.autoComplete}
        />
      ) : (
        <Input id={id} name={name} required aria-invalid={!!message} {...input} />
      )}
      {message ? (
        <FieldError>{message}</FieldError>
      ) : (
        hint && <FieldDescription>{hint}</FieldDescription>
      )}
    </Field>
  );
}

/** Errors that do not belong to one field (409, 429, network). */
export function GeneralError({ error }: { error?: Error }) {
  if (!error || (error instanceof ApiError && error.problem.errors)) return null;
  return (
    <Alert variant="destructive">
      <AlertDescription>{error.message}</AlertDescription>
    </Alert>
  );
}

export function asError(e: unknown, fallback = "Something went wrong."): Error {
  return e instanceof Error ? e : new Error(fallback);
}
