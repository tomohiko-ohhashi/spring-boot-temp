"use client";

import { useState } from "react";
import { toast } from "sonner";
import { PencilIcon, SearchIcon, Trash2Icon, XIcon } from "lucide-react";
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from "@/components/ui/alert-dialog";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardAction,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { ApiError } from "@/lib/api/problem";
import { highlight } from "@/lib/highlight";
import { type Note, useCreateNote, useDeleteNote, useNotes, useUpdateNote } from "@/lib/queries";
import { useI18n } from "@/i18n/provider";
import { NoteAttachments } from "./note-attachments";
import { NoteForm } from "./note-form";

export function NotesView() {
  const { m } = useI18n();
  const t = m.notes;
  const [query, setQuery] = useState("");
  const notes = useNotes(query);
  const create = useCreateNote();

  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-semibold tracking-tight">{t.title}</h1>

      <Card>
        <CardHeader>
          <CardTitle>{t.new}</CardTitle>
        </CardHeader>
        <CardContent>
          <NoteForm
            submitLabel={t.add}
            pending={create.isPending}
            onSubmit={(draft) =>
              create.mutateAsync(draft).then(
                () => toast.success(t.added),
                (e: Error) => toast.error(e.message),
              )
            }
          />
        </CardContent>
      </Card>

      <form
        role="search"
        className="flex gap-2"
        onSubmit={(event) => {
          event.preventDefault();
          const q = new FormData(event.currentTarget).get("q");
          setQuery(typeof q === "string" ? q.trim() : "");
        }}
      >
        <Input
          name="q"
          type="search"
          maxLength={100}
          aria-label={t.searchLabel}
          placeholder={t.searchPlaceholder}
        />
        <Button type="submit" variant="outline">
          <SearchIcon aria-hidden />
          {t.search}
        </Button>
        {query && (
          <Button type="reset" variant="ghost" onClick={() => setQuery("")} aria-label={t.clear}>
            <XIcon aria-hidden />
            {t.clear}
          </Button>
        )}
      </form>

      {notes.isPending ? (
        <div className="flex flex-col gap-3">
          <Skeleton className="h-24" />
          <Skeleton className="h-24" />
        </div>
      ) : notes.isError ? (
        <Alert variant="destructive">
          <AlertDescription>{t.loadFailed(notes.error.message)}</AlertDescription>
        </Alert>
      ) : notes.data.pages[0].items.length === 0 ? (
        <p className="py-8 text-center text-muted-foreground">
          {query ? t.noMatch(query) : t.none}
        </p>
      ) : (
        <ul className="flex flex-col gap-3">
          {notes.data.pages.flatMap((page) =>
            page.items.map((note) => (
              <li key={note.id}>
                <NoteCard note={note} query={query} />
              </li>
            )),
          )}
        </ul>
      )}

      {notes.hasNextPage && (
        <Button
          variant="outline"
          className="self-center"
          disabled={notes.isFetchingNextPage}
          onClick={() => notes.fetchNextPage()}
        >
          {notes.isFetchingNextPage ? m.common.loading : m.common.loadMore}
        </Button>
      )}
    </div>
  );
}

function NoteCard({ note, query }: { note: Note; query: string }) {
  const { m, format } = useI18n();
  const t = m.notes;
  const [editing, setEditing] = useState(false);
  const update = useUpdateNote();
  const remove = useDeleteNote();
  const updatedAt = format.dateTime(note.updatedAt);

  if (editing) {
    return (
      <Card>
        <CardContent>
          <NoteForm
            initial={note}
            submitLabel={m.common.save}
            pending={update.isPending}
            onCancel={() => setEditing(false)}
            onSubmit={(draft) =>
              update.mutateAsync({ id: note.id, version: note.version, ...draft }).then(
                () => {
                  setEditing(false);
                  toast.success(t.saved);
                },
                (e: Error) =>
                  toast.error(
                    e instanceof ApiError && e.type === "conflict" ? t.conflict : e.message,
                  ),
              )
            }
          />
        </CardContent>
      </Card>
    );
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle>
          <Marked text={note.title} query={query} />
        </CardTitle>
        <CardDescription>{t.updated(updatedAt)}</CardDescription>
        <CardAction className="flex gap-1">
          <Button
            variant="ghost"
            size="icon-sm"
            aria-label={m.common.edit}
            onClick={() => setEditing(true)}
          >
            <PencilIcon />
          </Button>
          <AlertDialog>
            <AlertDialogTrigger
              render={<Button variant="ghost" size="icon-sm" aria-label={m.common.delete} />}
            >
              <Trash2Icon />
            </AlertDialogTrigger>
            <AlertDialogContent>
              <AlertDialogHeader>
                <AlertDialogTitle>{t.deleteTitle}</AlertDialogTitle>
                <AlertDialogDescription>{t.deleteText(note.title)}</AlertDialogDescription>
              </AlertDialogHeader>
              <AlertDialogFooter>
                <AlertDialogCancel>{m.common.cancel}</AlertDialogCancel>
                <AlertDialogAction
                  variant="destructive"
                  onClick={() =>
                    remove.mutate(note.id, {
                      onSuccess: () => toast.success(t.deleted),
                      onError: (e) => toast.error(e.message),
                    })
                  }
                >
                  {m.common.delete}
                </AlertDialogAction>
              </AlertDialogFooter>
            </AlertDialogContent>
          </AlertDialog>
        </CardAction>
      </CardHeader>
      <CardContent className="flex flex-col gap-3">
        {note.body && (
          <p className="whitespace-pre-wrap text-sm">
            <Marked text={note.body} query={query} />
          </p>
        )}
        <NoteAttachments noteId={note.id} count={note.attachmentCount} />
      </CardContent>
    </Card>
  );
}

/** The text with the searched words marked. */
function Marked({ text, query }: { text: string; query: string }) {
  return highlight(text, query).map((part, index) =>
    part.match ? (
      <mark
        key={index}
        className="rounded-sm bg-yellow-200 px-0.5 text-inherit dark:bg-yellow-700/60"
      >
        {part.text}
      </mark>
    ) : (
      part.text
    ),
  );
}
