"use client";

import type { Route } from "next";
import { useRouter } from "next/navigation";
import { useMemo } from "react";
import type { AppHref } from "@/lib/routes";

/** useRouter whose push and replace take the app's URLs (see lib/routes.ts). */
export function useAppRouter() {
  const router = useRouter();
  return useMemo(
    () => ({
      push: (href: AppHref) => router.push(href as Route),
      replace: (href: AppHref) => router.replace(href as Route),
      refresh: () => router.refresh(),
      back: () => router.back(),
    }),
    [router],
  );
}
