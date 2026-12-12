"use client";

import Link from "@/components/link";
import { useState } from "react";
import { toast } from "sonner";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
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
import { can } from "@/lib/permissions";
import {
  type User,
  type UserFilter,
  useAdminRoles,
  useAdminUsers,
  useChangeUserRole,
  useCurrentUser,
  useSetUserEnabled,
} from "@/lib/queries";
import { roleLabel } from "@/lib/roles";
import { useI18n } from "@/i18n/provider";

export function AdminUsersView() {
  const { m } = useI18n();
  const t = m.admin.users;
  const [page, setPage] = useState(0);
  const [filter, setFilter] = useState<UserFilter>({ q: "", role: "", enabled: "" });
  const users = useAdminUsers(filter, page);
  const { data: me } = useCurrentUser();
  const canWrite = can(me, "USER_WRITE");

  if (users.isError) {
    const forbidden = users.error instanceof ApiError && users.error.status === 403;
    return (
      <Alert variant="destructive">
        <AlertDescription>{forbidden ? t.forbidden : users.error.message}</AlertDescription>
      </Alert>
    );
  }

  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-semibold tracking-tight">{m.admin.sections.users}</h1>
      {!canWrite && <p className="text-sm text-muted-foreground">{t.readOnly}</p>}
      <UserFilterForm
        onSearch={(next) => {
          setFilter(next);
          setPage(0);
        }}
      />
      {users.isPending ? (
        <Skeleton className="h-48" />
      ) : users.data.content.length === 0 ? (
        <p className="text-sm text-muted-foreground">{t.none}</p>
      ) : (
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{m.admin.name}</TableHead>
              <TableHead>{m.auth.email}</TableHead>
              <TableHead>{m.admin.role}</TableHead>
              <TableHead>{m.admin.status}</TableHead>
              <TableHead className="text-right">{t.lastLogin}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {users.data.content.map((user) => (
              <UserRow key={user.id} user={user} editable={canWrite && user.id !== me?.id} />
            ))}
          </TableBody>
        </Table>
      )}
      {users.data && users.data.totalPages > 1 && (
        <div className="flex justify-end gap-2">
          <Button variant="outline" disabled={page === 0} onClick={() => setPage(page - 1)}>
            {m.admin.previous}
          </Button>
          <Button
            variant="outline"
            disabled={page + 1 >= users.data.totalPages}
            onClick={() => setPage(page + 1)}
          >
            {m.admin.next}
          </Button>
        </div>
      )}
      <RolesCard />
    </div>
  );
}

/** Controls show only with USER_WRITE, and never for yourself (the backend refuses both). */
function UserRow({ user, editable }: { user: User; editable: boolean }) {
  const { m, format } = useI18n();
  const t = m.admin.users;
  const roles = useAdminRoles();
  const changeRole = useChangeUserRole();
  const setEnabled = useSetUserEnabled();
  const report = { onError: (e: Error) => toast.error(e.message) };

  return (
    <TableRow>
      <TableCell className="font-medium">{user.displayName}</TableCell>
      <TableCell>
        <Link href={`/admin/users/${user.id}`} className="underline-offset-4 hover:underline">
          {user.email}
        </Link>
      </TableCell>
      <TableCell>
        {editable && roles.data ? (
          <select
            aria-label={t.roleOf(user.email)}
            className="h-8 rounded-md border bg-background px-2 text-sm"
            value={user.role}
            disabled={changeRole.isPending}
            onChange={(event) =>
              changeRole.mutate(
                { id: user.id, role: event.target.value as User["role"] },
                {
                  ...report,
                  onSuccess: (updated) =>
                    toast.success(t.roleChanged(updated.email, roleLabel(updated.role, m))),
                },
              )
            }
          >
            {roles.data.map((role) => (
              <option key={role.name} value={role.name}>
                {roleLabel(role.name, m)}
              </option>
            ))}
          </select>
        ) : (
          <Badge variant={user.role === "USER" ? "secondary" : "default"}>
            {roleLabel(user.role, m)}
          </Badge>
        )}
      </TableCell>
      <TableCell>
        <div className="flex items-center gap-2">
          <Badge variant={user.enabled ? "secondary" : "destructive"}>
            {user.enabled ? m.admin.active : m.admin.disabled}
          </Badge>
          {editable && (
            <Button
              variant="outline"
              size="sm"
              disabled={setEnabled.isPending}
              onClick={() => setEnabled.mutate({ id: user.id, enabled: !user.enabled }, report)}
            >
              {user.enabled ? t.disable : t.enable}
            </Button>
          )}
        </div>
      </TableCell>
      <TableCell className="text-right">
        {user.lastLoginAt ? format.dateTime(user.lastLoginAt) : m.admin.never}
      </TableCell>
    </TableRow>
  );
}

/** Search by email or name, and narrow down by role and status. */
function UserFilterForm({ onSearch }: { onSearch: (filter: UserFilter) => void }) {
  const { m } = useI18n();
  const t = m.admin.users;
  const roles = useAdminRoles();
  return (
    <form
      role="search"
      className="flex flex-wrap gap-2"
      onSubmit={(event) => {
        event.preventDefault();
        const form = new FormData(event.currentTarget);
        onSearch({
          q: String(form.get("q")).trim(),
          role: String(form.get("role")) as UserFilter["role"],
          enabled: String(form.get("enabled")) as UserFilter["enabled"],
        });
      }}
    >
      <Input
        name="q"
        type="search"
        aria-label={t.searchLabel}
        placeholder={t.searchPlaceholder}
        className="w-56"
      />
      <select name="role" aria-label={m.admin.role} className={selectClass} defaultValue="">
        <option value="">{t.everyRole}</option>
        {roles.data?.map((role) => (
          <option key={role.name} value={role.name}>
            {roleLabel(role.name, m)}
          </option>
        ))}
      </select>
      <select name="enabled" aria-label={m.admin.status} className={selectClass} defaultValue="">
        <option value="">{t.anyStatus}</option>
        <option value="true">{m.admin.active}</option>
        <option value="false">{m.admin.disabled}</option>
      </select>
      <Button type="submit" variant="outline">
        {m.admin.search}
      </Button>
    </form>
  );
}

const selectClass = "h-9 rounded-md border bg-background px-2 text-sm";

function RolesCard() {
  const { m } = useI18n();
  const t = m.admin.users;
  const roles = useAdminRoles();
  return (
    <Card>
      <CardHeader>
        <CardTitle>{t.roles}</CardTitle>
        <CardDescription>{t.rolesText}</CardDescription>
      </CardHeader>
      <CardContent>
        {roles.isPending ? (
          <Skeleton className="h-24" />
        ) : roles.isError ? (
          <Alert variant="destructive">
            <AlertDescription>{roles.error.message}</AlertDescription>
          </Alert>
        ) : (
          <dl className="grid gap-3 text-sm sm:grid-cols-[8rem_1fr]">
            {roles.data.map((role) => (
              <div key={role.name} className="contents">
                <dt className="font-medium">{roleLabel(role.name, m)}</dt>
                <dd className="flex flex-wrap items-center gap-2 text-muted-foreground">
                  {t.roleDescriptions[role.name] ?? role.description}
                  {role.permissions.map((permission) => (
                    <Badge key={permission} variant="outline">
                      {permission}
                    </Badge>
                  ))}
                </dd>
              </div>
            ))}
          </dl>
        )}
      </CardContent>
    </Card>
  );
}
