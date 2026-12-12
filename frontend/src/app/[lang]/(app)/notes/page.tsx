import { NotesView } from "@/components/notes/notes-view";
import { titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.notes.title);

export default function NotesPage() {
  return <NotesView />;
}
