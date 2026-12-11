"use client";

import type { Route } from "next";
import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { Suspense } from "react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { ApiError } from "@/lib/api/problem";
import {
  AUDIT_ACTIONS,
  type AuditAction,
  type AuditEvent,
  actionLabel,
  describeDetails,
} from "@/lib/audit";
import { type AuditFilter, useAuditEvents } from "@/lib/queries";
import { describeUserAgent } from "@/lib/user-agent";

/**
 * The audit log: who did what, to whom, when and from where. The filter lives in the URL
 * (?action=&email=&user=&from=&to=), so a view can be shared and the user page links to its user.
 */
export function AdminAuditView() {
  return (
    <div className="flex flex-col gap-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">Audit log</h1>
        <p className="text-sm text-muted-foreground">
          Logins, account changes and what admins did. Records cannot be changed, and are deleted
          after app.audit.retention.
        </p>
      </div>
      {/* The filter comes from the URL, which a prerendered page only knows in the browser. */}
      <Suspense fallback={<Skeleton className="h-48" />}>
        <FilteredAuditLog />
      </Suspense>
    </div>
  );
}

function FilteredAuditLog() {
  const params = useSearchParams();
  const router = useRouter();
  const pathname = usePathname();
  const filter: AuditFilter = {
    action: AUDIT_ACTIONS.find((a) => a === params.get("action")) ?? "",
    user: params.get("user") ?? "",
    email: params.get("email") ?? "",
    from: params.get("from") ?? "",
    to: params.get("to") ?? "",
  };

  return (
    <>
      <AuditFilterForm
        // A new key resets the inputs when the URL changes (back button, a link).
        key={params.toString()}
        filter={filter}
        onSearch={(next) => {
          const query = new URLSearchParams(
            Object.entries(next).filter(([, value]) => value !== ""),
          );
          router.replace((query.size ? `${pathname}?${query}` : pathname) as Route);
        }}
      />
      <AuditTable filter={filter} />
    </>
  );
}

function AuditFilterForm({
  filter,
  onSearch,
}: {
  filter: AuditFilter;
  onSearch: (filter: AuditFilter) => void;
}) {
  return (
    <form
      role="search"
      className="flex flex-wrap items-end gap-2"
      onSubmit={(event) => {
        event.preventDefault();
        const form = new FormData(event.currentTarget);
        onSearch({
          action: String(form.get("action")) as AuditAction | "",
          user: filter.user,
          email: String(form.get("email")).trim(),
          from: String(form.get("from")),
          to: String(form.get("to")),
        });
      }}
    >
      <select
        name="action"
        aria-label="Action"
        className={selectClass}
        defaultValue={filter.action}
      >
        <option value="">Every action</option>
        {AUDIT_ACTIONS.map((action) => (
          <option key={action} value={action}>
            {actionLabel(action)}
          </option>
        ))}
      </select>
      <Input
        name="email"
        type="search"
        aria-label="Email starts with"
        placeholder="Email starts with"
        defaultValue={filter.email}
        className="w-56"
      />
      <label className="flex items-center gap-1 text-sm text-muted-foreground">
        From
        <Input name="from" type="date" defaultValue={filter.from} className="w-40" />
      </label>
      <label className="flex items-center gap-1 text-sm text-muted-foreground">
        To
        <Input name="to" type="date" defaultValue={filter.to} className="w-40" />
      </label>
      <Button type="submit" variant="outline">
        Search
      </Button>
      {filter.user && (
        <Badge variant="secondary" className="h-9 gap-2">
          One user only
          <Link href="/admin/audit" className="underline">
            Show everyone
          </Link>
        </Badge>
      )}
    </form>
  );
}

const selectClass = "h-9 rounded-md border bg-background px-2 text-sm";

function AuditTable({ filter }: { filter: AuditFilter }) {
  const events = useAuditEvents(filter);

  if (events.isPending) return <Skeleton className="h-48" />;
  if (events.isError) {
    const forbidden = events.error instanceof ApiError && events.error.status === 403;
    return (
      <Alert variant="destructive">
        <AlertDescription>
          {forbidden ? "You do not have permission to read the audit log." : events.error.message}
        </AlertDescription>
      </Alert>
    );
  }

  const rows = events.data.pages.flatMap((page) => page.items);
  if (rows.length === 0) {
    return <p className="text-sm text-muted-foreground">Nothing matches.</p>;
  }
  return (
    <div className="flex flex-col gap-3">
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>When</TableHead>
            <TableHead>Action</TableHead>
            <TableHead>Who</TableHead>
            <TableHead>To what</TableHead>
            <TableHead>From</TableHead>
            <TableHead>Details</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {rows.map((event) => (
            <AuditRow key={event.id} event={event} />
          ))}
        </TableBody>
      </Table>
      {events.hasNextPage && (
        <Button
          variant="outline"
          className="self-center"
          disabled={events.isFetchingNextPage}
          onClick={() => events.fetchNextPage()}
        >
          {events.isFetchingNextPage ? "Loading…" : "Load more"}
        </Button>
      )}
    </div>
  );
}

function AuditRow({ event }: { event: AuditEvent }) {
  return (
    <TableRow data-testid="audit-row">
      <TableCell className="whitespace-nowrap tabular-nums">
        {new Date(event.occurredAt).toLocaleString()}
      </TableCell>
      <TableCell>
        <Badge variant={event.action === "LOGIN_FAILED" ? "outline" : "secondary"}>
          {actionLabel(event.action)}
        </Badge>
      </TableCell>
      <TableCell className="max-w-64 whitespace-normal break-all">
        {event.actorId ? (
          <Link href={`/admin/users/${event.actorId}`} className="hover:underline">
            {event.actorEmail ?? event.actorId}
          </Link>
        ) : (
          <span className="text-muted-foreground">
            {event.actorEmail ? `${event.actorEmail} (not logged in)` : "Not logged in"}
          </span>
        )}
      </TableCell>
      <TableCell>
        {event.targetType === "user" && event.targetId && event.targetId !== event.actorId ? (
          <Link href={`/admin/users/${event.targetId}`} className="hover:underline">
            User
          </Link>
        ) : event.targetType && event.targetType !== "user" ? (
          <span>{event.targetType}</span>
        ) : (
          <span className="text-muted-foreground">—</span>
        )}
      </TableCell>
      <TableCell className="text-xs text-muted-foreground">
        <div>{event.clientIp ?? "—"}</div>
        <div>{event.userAgent ? describeUserAgent(event.userAgent) : ""}</div>
      </TableCell>
      <TableCell className="max-w-72 text-xs whitespace-normal break-words">
        {describeDetails(event.details).map((line) => (
          <div key={line}>{line}</div>
        ))}
      </TableCell>
    </TableRow>
  );
}
