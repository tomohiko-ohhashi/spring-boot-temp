"use client";

import { CheckCheckIcon, ChevronRightIcon } from "lucide-react";
import { LoadMore } from "@/components/layout/load-more";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import {
  type AppNotification,
  useMarkAllNotificationsRead,
  useMarkNotificationRead,
  useNotifications,
} from "@/lib/queries";
import type { AppHref } from "@/lib/routes";
import { useAppRouter } from "@/lib/use-app-router";
import { cn } from "@/lib/utils";
import { useI18n } from "@/i18n/provider";

export function NotificationsView() {
  const { m } = useI18n();
  const t = m.notifications;
  const notifications = useNotifications();
  const markAll = useMarkAllNotificationsRead();
  const items = notifications.data?.pages.flatMap((page) => page.items) ?? [];
  const anyUnread = items.some((item) => !item.readAt);

  return (
    <div className="flex flex-col gap-6">
      <div className="flex items-center gap-3">
        <h1 className="text-2xl font-semibold tracking-tight">{m.shell.notifications}</h1>
        <Button
          variant="outline"
          size="sm"
          className="ml-auto"
          disabled={!anyUnread || markAll.isPending}
          onClick={() => markAll.mutate()}
        >
          <CheckCheckIcon data-icon="inline-start" />
          {t.markAllRead}
        </Button>
      </div>

      {notifications.isPending ? (
        <div className="flex flex-col gap-2">
          <Skeleton className="h-16" />
          <Skeleton className="h-16" />
        </div>
      ) : notifications.isError ? (
        <Alert variant="destructive">
          <AlertDescription>{t.loadFailed(notifications.error.message)}</AlertDescription>
        </Alert>
      ) : items.length === 0 ? (
        <p className="py-8 text-center text-muted-foreground">{t.none}</p>
      ) : (
        <ul className="flex flex-col divide-y rounded-xl border">
          {items.map((item) => (
            <li key={item.id}>
              <NotificationRow item={item} />
            </li>
          ))}
        </ul>
      )}

      <LoadMore
        hasMore={notifications.hasNextPage}
        loading={notifications.isFetchingNextPage}
        onLoadMore={() => notifications.fetchNextPage()}
      />
    </div>
  );
}

/** Opening a notification marks it read, then follows its link if it has one. */
function NotificationRow({ item }: { item: AppNotification }) {
  const router = useAppRouter();
  const { m, format } = useI18n();
  const markRead = useMarkNotificationRead();
  const unread = !item.readAt;

  function open() {
    if (unread) markRead.mutate(item.id);
    if (item.link) router.push(item.link as AppHref);
  }

  return (
    <button
      type="button"
      onClick={open}
      className="flex w-full items-start gap-3 px-4 py-3 text-left transition-colors hover:bg-muted/50"
    >
      <span
        aria-hidden
        className={cn("mt-1.5 size-2 shrink-0 rounded-full", unread && "bg-primary")}
      />
      <span className="flex min-w-0 flex-1 flex-col gap-0.5">
        <span className={cn("text-sm", unread ? "font-semibold" : "text-muted-foreground")}>
          {unread && <span className="sr-only">{m.notifications.unread}</span>}
          {item.title}
        </span>
        {item.body && (
          <span className="text-sm whitespace-pre-line text-muted-foreground">{item.body}</span>
        )}
        <span className="text-xs text-muted-foreground">{format.dateTime(item.createdAt)}</span>
      </span>
      {item.link && <ChevronRightIcon aria-hidden className="mt-1 size-4 text-muted-foreground" />}
    </button>
  );
}
