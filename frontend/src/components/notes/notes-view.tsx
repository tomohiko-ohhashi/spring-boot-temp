"use client";

import { useState } from "react";
import { toast } from "sonner";
import { PencilIcon, Trash2Icon } from "lucide-react";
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
import { Skeleton } from "@/components/ui/skeleton";
import { ApiError } from "@/lib/api/problem";
import { type Note, useCreateNote, useDeleteNote, useNotes, useUpdateNote } from "@/lib/queries";
import { NoteForm } from "./note-form";

export function NotesView() {
  const [page, setPage] = useState(0);
  const notes = useNotes(page);
  const create = useCreateNote();

  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-semibold tracking-tight">Notes</h1>

      <Card>
        <CardHeader>
          <CardTitle>New note</CardTitle>
        </CardHeader>
        <CardContent>
          <NoteForm
            submitLabel="Add note"
            pending={create.isPending}
            onSubmit={(draft) =>
              create.mutateAsync(draft).then(
                () => toast.success("Note added."),
                (e: Error) => toast.error(e.message),
              )
            }
          />
        </CardContent>
      </Card>

      {notes.isPending ? (
        <div className="flex flex-col gap-3">
          <Skeleton className="h-24" />
          <Skeleton className="h-24" />
        </div>
      ) : notes.isError ? (
        <Alert variant="destructive">
          <AlertDescription>Could not load notes: {notes.error.message}</AlertDescription>
        </Alert>
      ) : notes.data.content.length === 0 ? (
        <p className="py-8 text-center text-muted-foreground">
          No notes yet. Write your first one.
        </p>
      ) : (
        <ul className="flex flex-col gap-3">
          {notes.data.content.map((note) => (
            <li key={note.id}>
              <NoteCard note={note} />
            </li>
          ))}
        </ul>
      )}

      {notes.data && notes.data.totalPages > 1 && (
        <div className="flex items-center justify-between text-sm">
          <Button variant="outline" disabled={page === 0} onClick={() => setPage(page - 1)}>
            Previous
          </Button>
          <span className="text-muted-foreground">
            Page {page + 1} of {notes.data.totalPages}
          </span>
          <Button
            variant="outline"
            disabled={page + 1 >= notes.data.totalPages}
            onClick={() => setPage(page + 1)}
          >
            Next
          </Button>
        </div>
      )}
    </div>
  );
}

function NoteCard({ note }: { note: Note }) {
  const [editing, setEditing] = useState(false);
  const update = useUpdateNote();
  const remove = useDeleteNote();
  const updatedAt = new Date(note.updatedAt).toLocaleString();

  if (editing) {
    return (
      <Card>
        <CardContent>
          <NoteForm
            initial={note}
            submitLabel="Save"
            pending={update.isPending}
            onCancel={() => setEditing(false)}
            onSubmit={(draft) =>
              update.mutateAsync({ id: note.id, version: note.version, ...draft }).then(
                () => {
                  setEditing(false);
                  toast.success("Note saved.");
                },
                (e: Error) =>
                  toast.error(
                    e instanceof ApiError && e.status === 409
                      ? "Someone else changed this note. It has been reloaded."
                      : e.message,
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
        <CardTitle>{note.title}</CardTitle>
        <CardDescription>Updated {updatedAt}</CardDescription>
        <CardAction className="flex gap-1">
          <Button variant="ghost" size="icon-sm" aria-label="Edit" onClick={() => setEditing(true)}>
            <PencilIcon />
          </Button>
          <AlertDialog>
            <AlertDialogTrigger
              render={<Button variant="ghost" size="icon-sm" aria-label="Delete" />}
            >
              <Trash2Icon />
            </AlertDialogTrigger>
            <AlertDialogContent>
              <AlertDialogHeader>
                <AlertDialogTitle>Delete this note?</AlertDialogTitle>
                <AlertDialogDescription>
                  “{note.title}” will be gone for good.
                </AlertDialogDescription>
              </AlertDialogHeader>
              <AlertDialogFooter>
                <AlertDialogCancel>Cancel</AlertDialogCancel>
                <AlertDialogAction
                  variant="destructive"
                  onClick={() =>
                    remove.mutate(note.id, {
                      onSuccess: () => toast.success("Note deleted."),
                      onError: (e) => toast.error(e.message),
                    })
                  }
                >
                  Delete
                </AlertDialogAction>
              </AlertDialogFooter>
            </AlertDialogContent>
          </AlertDialog>
        </CardAction>
      </CardHeader>
      {note.body && (
        <CardContent>
          <p className="whitespace-pre-wrap text-sm">{note.body}</p>
        </CardContent>
      )}
    </Card>
  );
}
