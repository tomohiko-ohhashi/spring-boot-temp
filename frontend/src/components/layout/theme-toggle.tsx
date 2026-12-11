"use client";

import { MonitorIcon, MoonIcon, SunIcon } from "lucide-react";
import { useTheme } from "next-themes";
import { Button } from "@/components/ui/button";
import { useHydrated } from "@/lib/use-hydrated";

const NEXT = { system: "light", light: "dark", dark: "system" } as const;
const ICON = { system: MonitorIcon, light: SunIcon, dark: MoonIcon };
const LABEL = { system: "Theme: system", light: "Theme: light", dark: "Theme: dark" };

/**
 * Cycles light → dark → system. next-themes keeps the choice in localStorage and sets the `dark`
 * class on <html> before the page paints, so there is no flash of the wrong theme.
 */
export function ThemeToggle() {
  const { theme, setTheme } = useTheme();
  // The stored theme is only known in the browser; render the neutral icon until then.
  const current = useHydrated() && (theme === "light" || theme === "dark") ? theme : "system";
  const Icon = ICON[current];
  return (
    <Button
      variant="ghost"
      size="icon-sm"
      aria-label={`${LABEL[current]} (change)`}
      title={LABEL[current]}
      onClick={() => setTheme(NEXT[current])}
    >
      <Icon />
    </Button>
  );
}
