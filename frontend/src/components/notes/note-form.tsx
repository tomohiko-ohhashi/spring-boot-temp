"use client";

import { useId, useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import { Field, FieldError, FieldGroup, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { fieldErrors } from "@/lib/api/validation";
import { zCreateNoteRequest } from "@/lib/api/zod.gen";
import { useI18n } from "@/i18n/provider";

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
  const { m } = useI18n();
  const id = useId();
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
          <FieldLabel htmlFor={`title-${id}`}>{m.notes.fieldTitle}</FieldLabel>
          <Input
            id={`title-${id}`}
            name="title"
            defaultValue={initial.title}
            aria-invalid={!!titleError}
            maxLength={200}
          />
          <FieldError>{titleError}</FieldError>
        </Field>
        <Field>
          <FieldLabel htmlFor={`body-${id}`}>{m.notes.fieldBody}</FieldLabel>
          <Textarea id={`body-${id}`} name="body" defaultValue={initial.body} rows={4} />
        </Field>
        <div className="flex gap-2">
          <Button type="submit" disabled={pending}>
            {submitLabel}
          </Button>
          {onCancel && (
            <Button type="button" variant="ghost" onClick={onCancel}>
              {m.common.cancel}
            </Button>
          )}
        </div>
      </FieldGroup>
    </form>
  );
}
