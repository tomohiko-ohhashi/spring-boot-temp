"use client";

import { useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import { Field, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { fieldErrors } from "@/lib/api/validation";
import { zCreateNoteRequest } from "@/lib/api/zod.gen";

export type NoteDraft = { title: string; body: string };

/** Shared by "new note" and "edit note". Checks the backend's rules before sending. */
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
    const draft = { title: String(form.get("title")).trim(), body: String(form.get("body")) };
    const errors = fieldErrors(zCreateNoteRequest, draft);
    setTitleError(errors?.title);
    if (errors) return;
    await onSubmit(draft);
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
