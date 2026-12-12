"use client";

import { MegaphoneIcon } from "lucide-react";
import { usePublicSettings } from "@/lib/queries";

/** The announcement admins set on the settings screen, above every page; nothing when empty. */
export function Announcement() {
  const { data } = usePublicSettings();
  if (!data?.announcement) return null;
  return (
    <div
      role="status"
      className="flex items-center justify-center gap-2 border-b bg-muted px-4 py-2 text-center text-sm"
    >
      <MegaphoneIcon className="size-4 shrink-0" aria-hidden />
      {data.announcement}
    </div>
  );
}
