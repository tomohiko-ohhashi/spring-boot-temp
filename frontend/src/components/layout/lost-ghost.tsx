"use client";

import { GhostIcon } from "lucide-react";
import { useState } from "react";
import { useI18n } from "@/i18n/provider";

/** The 404 page's mascot: it floats, and says something new each time it is poked. */
export function LostGhost() {
  const { m } = useI18n();
  const lines = m.shell.notFound.lines;
  const [pokes, setPokes] = useState(0);
  const line = pokes === 0 ? "…" : lines[(pokes - 1) % lines.length];

  return (
    <div className="flex flex-col items-center gap-3">
      <p
        aria-live="polite"
        className="min-h-10 rounded-2xl border bg-card px-4 py-2 text-sm text-card-foreground shadow-sm"
      >
        {line}
      </p>
      {/* The button holds still (an easy target); only the ghost inside it floats. */}
      <button
        type="button"
        onClick={() => setPokes((n) => n + 1)}
        aria-label={m.shell.notFound.poke}
        className="rounded-full p-5 text-muted-foreground transition-colors outline-none hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50"
      >
        <span className="block motion-safe:animate-float">
          {/* A new key replays the spin on every poke. */}
          <GhostIcon
            key={pokes}
            strokeWidth={1.5}
            className={`size-24 ${pokes > 0 ? "motion-safe:animate-spin-once" : ""}`}
          />
        </span>
      </button>
    </div>
  );
}
