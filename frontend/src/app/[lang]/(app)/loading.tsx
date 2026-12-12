"use client";

import { Skeleton } from "@/components/ui/skeleton";
import { useI18n } from "@/i18n/provider";

/**
 * Shown at once while a page under (app) is being prepared, so a click always answers right away.
 * Pages can have their own loading.tsx, or finer <Suspense> boundaries (see shop/page.tsx).
 */
export default function Loading() {
  const { m } = useI18n();
  return (
    <div aria-busy="true" aria-label={m.common.loading} className="flex flex-col gap-6">
      <Skeleton className="h-8 w-40" />
      <Skeleton className="h-32" />
      <Skeleton className="h-24" />
    </div>
  );
}
