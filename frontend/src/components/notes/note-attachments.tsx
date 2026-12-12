"use client";

import { useId, useState } from "react";
import { toast } from "sonner";
import {
  ChevronDownIcon,
  ChevronRightIcon,
  DownloadIcon,
  FileTextIcon,
  PaperclipIcon,
  Trash2Icon,
  UploadIcon,
} from "lucide-react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button, buttonVariants } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { fileExtension, formatFileSize } from "@/lib/file-size";
import {
  type Attachment,
  attachmentUrl,
  useAttachments,
  useDeleteAttachment,
  useUploadAttachment,
} from "@/lib/queries";
import { useI18n } from "@/i18n/provider";

/**
 * The files of one note. Collapsed by default, so the notes page does not load every note's
 * list; the count comes with the note itself.
 */
export function NoteAttachments({ noteId, count }: { noteId: string; count: number }) {
  const [open, setOpen] = useState(false);
  const { m } = useI18n();
  const label = m.notes.files.count(count);

  return (
    <div className="flex flex-col gap-3">
      <Button
        variant="ghost"
        size="sm"
        className="self-start text-muted-foreground"
        aria-expanded={open}
        onClick={() => setOpen(!open)}
      >
        {open ? <ChevronDownIcon /> : <ChevronRightIcon />}
        <PaperclipIcon />
        {label}
      </Button>
      {open && <AttachmentList noteId={noteId} />}
    </div>
  );
}

function AttachmentList({ noteId }: { noteId: string }) {
  const attachments = useAttachments(noteId);
  const upload = useUploadAttachment(noteId);
  const inputId = useId();
  const { m } = useI18n();
  const t = m.notes.files;

  if (attachments.isPending) return <Skeleton className="h-16" />;
  if (attachments.isError) {
    return (
      <Alert variant="destructive">
        <AlertDescription>{t.loadFailed(attachments.error.message)}</AlertDescription>
      </Alert>
    );
  }

  const { items, maxSize, maxCount, allowedTypes } = attachments.data;
  const full = items.length >= maxCount;

  // The backend checks all of this again (and the file's content); this only saves a round trip.
  function check(file: File): string | undefined {
    if (!allowedTypes.includes(fileExtension(file.name))) {
      return t.wrongType(allowedTypes.join(", "));
    }
    if (file.size === 0) return t.empty;
    if (file.size > maxSize) return t.tooBig(formatFileSize(maxSize));
    return undefined;
  }

  function onPick(input: HTMLInputElement) {
    const file = input.files?.[0];
    input.value = ""; // picking the same file again still fires change
    if (!file) return;
    const problem = check(file);
    if (problem) {
      toast.error(problem);
      return;
    }
    upload.mutate(file, {
      onSuccess: (saved) => toast.success(t.attached(saved.fileName)),
      onError: (e) => toast.error(e.message),
    });
  }

  return (
    <div className="flex flex-col gap-3">
      {items.length > 0 && (
        <ul className="flex flex-col gap-2">
          {items.map((item) => (
            <li key={item.id}>
              <AttachmentRow noteId={noteId} attachment={item} />
            </li>
          ))}
        </ul>
      )}
      <div className="flex flex-wrap items-center gap-3">
        {/* sr-only, not hidden: some Android browsers do not open the picker for a hidden input. */}
        <input
          id={inputId}
          type="file"
          className="sr-only"
          accept={allowedTypes.map((type) => `.${type}`).join(",")}
          disabled={full || upload.isPending}
          onChange={(e) => onPick(e.currentTarget)}
        />
        <label
          htmlFor={inputId}
          aria-disabled={full || upload.isPending}
          className={buttonVariants({
            variant: "outline",
            size: "sm",
            className: "cursor-pointer aria-disabled:pointer-events-none aria-disabled:opacity-50",
          })}
        >
          <UploadIcon />
          {upload.isPending ? t.uploading : t.attach}
        </label>
        <span className="text-xs text-muted-foreground">
          {full
            ? t.full(maxCount)
            : t.limits(formatFileSize(maxSize), maxCount, allowedTypes.join(", "))}
        </span>
      </div>
    </div>
  );
}

function AttachmentRow({ noteId, attachment }: { noteId: string; attachment: Attachment }) {
  const remove = useDeleteAttachment(noteId);
  const url = attachmentUrl(noteId, attachment.id);
  const { m } = useI18n();
  const t = m.notes.files;

  return (
    <div className="flex items-center gap-3 rounded-lg border p-2">
      {attachment.image ? (
        // A plain img: next/image would try to optimize a URL that needs the session cookie.
        // eslint-disable-next-line @next/next/no-img-element
        <img
          src={url}
          alt=""
          loading="lazy"
          className="size-12 shrink-0 rounded-md bg-muted object-cover"
        />
      ) : (
        <div className="flex size-12 shrink-0 items-center justify-center rounded-md bg-muted">
          <FileTextIcon className="size-5 text-muted-foreground" />
        </div>
      )}
      <div className="min-w-0 flex-1">
        <a
          href={url}
          target={attachment.image ? "_blank" : undefined}
          rel="noreferrer"
          className="block truncate text-sm font-medium hover:underline"
        >
          {attachment.fileName}
        </a>
        <p className="text-xs text-muted-foreground">{formatFileSize(attachment.size)}</p>
      </div>
      <a
        href={url}
        download={attachment.fileName}
        aria-label={t.download(attachment.fileName)}
        className={buttonVariants({ variant: "ghost", size: "icon-sm" })}
      >
        <DownloadIcon />
      </a>
      <Button
        variant="ghost"
        size="icon-sm"
        aria-label={t.delete(attachment.fileName)}
        disabled={remove.isPending}
        onClick={() =>
          remove.mutate(attachment.id, {
            onSuccess: () => toast.success(t.deleted(attachment.fileName)),
            onError: (e) => toast.error(e.message),
          })
        }
      >
        <Trash2Icon />
      </Button>
    </div>
  );
}
