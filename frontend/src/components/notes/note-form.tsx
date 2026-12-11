"use client";

import { useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import { Field, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";

export type NoteDraft = { title: string; body: string };

/** Shared by "new note" and "edit note". Validates like the backend (title 1–200 chars). */
export function NoteForm({
  initial = { title: "", body: "" },
  submitLabel,
  pending,
  onSubmit,
  onCancel,
}: {
  initial?: NoteDraft;
  submitLabel: string;
  pending: boolean;
  onSubmit: (draft: NoteDraft) => Promise<unknown>;
  onCancel?: () => void;
}) {
  const [titleError, setTitleError] = useState<string>();

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const formElement = event.currentTarget;
    const form = new FormData(formElement);
    const title = String(form.get("title")).trim();
    if (!title) {
      setTitleError("Title is required.");
      return;
    }
    if (title.length > 200) {
      setTitleError("Title must be 200 characters or fewer.");
      return;
    }
    setTitleError(undefined);
    await onSubmit({ title, body: String(form.get("body")) });
    if (!onCancel) formElement.reset();
  }

  return (
    <form onSubmit={handleSubmit} noValidate>
      <FieldGroup>
        <Field data-invalid={!!titleError}>
          <FieldLabel htmlFor={`title-${submitLabel}`}>Title</FieldLabel>
          <Input
            id={`title-${submitLabel}`}
            name="title"
            defaultValue={initial.title}
            aria-invalid={!!titleError}
            maxLength={200}
          />
          <FieldError>{titleError}</FieldError>
        </Field>
        <Field>
          <FieldLabel htmlFor={`body-${submitLabel}`}>Body</FieldLabel>
          <Textarea id={`body-${submitLabel}`} name="body" defaultValue={initial.body} rows={4} />
        </Field>
        <div className="flex gap-2">
          <Button type="submit" disabled={pending}>
            {submitLabel}
          </Button>
          {onCancel && (
            <Button type="button" variant="ghost" onClick={onCancel}>
              Cancel
            </Button>
          )}
        </div>
      </FieldGroup>
    </form>
  );
}
