"use client";

import { useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Field, FieldDescription, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { ApiError } from "@/lib/api/problem";
import { useSendNotice } from "@/lib/queries";

/** Sends a notice, such as planned maintenance, to every user's bell. */
export function AdminNoticesView() {
  const send = useSendNotice();
  const [error, setError] = useState<Error>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const formElement = event.currentTarget;
    const form = new FormData(formElement);
    const link = String(form.get("link")).trim();
    try {
      const recipients = await send.mutateAsync({
        title: String(form.get("title")).trim(),
        body: String(form.get("body")).trim(),
        ...(link ? { link } : {}),
      });
      toast.success(`Sent to ${recipients} ${recipients === 1 ? "user" : "users"}.`);
      formElement.reset();
    } catch (e) {
      setError(e instanceof Error ? e : new Error("Could not send the notice."));
    }
  }

  const fieldError = (name: string) =>
    error instanceof ApiError ? error.fieldError(name) : undefined;
  const generalError = error && !(error instanceof ApiError && error.problem.errors);
  const forbidden = error instanceof ApiError && error.status === 403;

  return (
    <Card>
      <CardHeader>
        <CardTitle>Send a notice</CardTitle>
        <CardDescription>
          Every user sees it under the bell, for example to announce maintenance. It cannot be taken
          back.
        </CardDescription>
      </CardHeader>
      <CardContent>
        <form onSubmit={onSubmit} noValidate>
          <FieldGroup>
            {generalError && (
              <Alert variant="destructive">
                <AlertDescription>
                  {forbidden
                    ? "You do not have permission to send notices (NOTICE_SEND)."
                    : error.message}
                </AlertDescription>
              </Alert>
            )}
            <Field data-invalid={!!fieldError("title")}>
              <FieldLabel htmlFor="title">Title</FieldLabel>
              <Input id="title" name="title" required maxLength={200} />
              <FieldError>{fieldError("title")}</FieldError>
            </Field>
            <Field data-invalid={!!fieldError("body")}>
              <FieldLabel htmlFor="body">Message</FieldLabel>
              <Textarea id="body" name="body" rows={4} maxLength={2000} />
              <FieldError>{fieldError("body")}</FieldError>
            </Field>
            <Field data-invalid={!!fieldError("link")}>
              <FieldLabel htmlFor="link">Link (optional)</FieldLabel>
              <Input id="link" name="link" placeholder="/shop" />
              {fieldError("link") ? (
                <FieldError>{fieldError("link")}</FieldError>
              ) : (
                <FieldDescription>A page in this app, starting with /.</FieldDescription>
              )}
            </Field>
            <Button type="submit" className="self-start" disabled={send.isPending}>
              {send.isPending ? "Sending…" : "Send to everyone"}
            </Button>
          </FieldGroup>
        </form>
      </CardContent>
    </Card>
  );
}
