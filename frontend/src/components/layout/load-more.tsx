"use client";

import { useEffect, useRef } from "react";
import { Button } from "@/components/ui/button";
import { useI18n } from "@/i18n/provider";

/**
 * Infinite scroll: loads the next page when this comes near the viewport (IntersectionObserver,
 * 300px early). It is also a real button, for keyboards and for screens tall enough to show the
 * whole first page without scrolling.
 */
export function LoadMore({
  hasMore,
  loading,
  onLoadMore,
}: {
  hasMore: boolean;
  loading: boolean;
  onLoadMore: () => void;
}) {
  const { m } = useI18n();
  const ref = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    const element = ref.current;
    if (!element || !hasMore || loading) return;
    const observer = new IntersectionObserver(
      (entries) => {
        if (entries.some((entry) => entry.isIntersecting)) onLoadMore();
      },
      { rootMargin: "300px" },
    );
    observer.observe(element);
    return () => observer.disconnect();
  }, [hasMore, loading, onLoadMore]);

  if (!hasMore) return null;
  return (
    <Button
      ref={ref}
      variant="outline"
      className="self-center"
      disabled={loading}
      onClick={onLoadMore}
    >
      {loading ? m.common.loading : m.common.loadMore}
    </Button>
  );
}
