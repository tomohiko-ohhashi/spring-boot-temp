"use client";

import { useState } from "react";
import { toast } from "sonner";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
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
  useAdminRoles,
  useAdminUsers,
  useChangeUserRole,
  useCurrentUser,
  useSetUserEnabled,
} from "@/lib/queries";
import { roleLabel } from "@/lib/roles";

export function AdminUsersView() {
  const [page, setPage] = useState(0);
  const users = useAdminUsers(page);
  const { data: me } = useCurrentUser();
  const canWrite = can(me, "USER_WRITE");

  if (users.isError) {
    const forbidden = users.error instanceof ApiError && users.error.status === 403;
    return (
      <Alert variant="destructive">
        <AlertDescription>
          {forbidden ? "You do not have permission to see users." : users.error.message}
        </AlertDescription>
      </Alert>
    );
  }

  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-semibold tracking-tight">Users</h1>
      {!canWrite && (
        <p className="text-sm text-muted-foreground">
          You can look at users. Changing roles needs the USER_WRITE permission.
        </p>
      )}
      {users.isPending ? (
        <Skeleton className="h-48" />
      ) : (
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>Name</TableHead>
              <TableHead>Email</TableHead>
              <TableHead>Role</TableHead>
              <TableHead>Status</TableHead>
              <TableHead className="text-right">Joined</TableHead>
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
            Previous
          </Button>
          <Button
            variant="outline"
            disabled={page + 1 >= users.data.totalPages}
            onClick={() => setPage(page + 1)}
          >
            Next
          </Button>
        </div>
      )}
      <RolesCard />
    </div>
  );
}

/** Controls show only with USER_WRITE, and never for yourself (the backend refuses both). */
function UserRow({ user, editable }: { user: User; editable: boolean }) {
  const roles = useAdminRoles();
  const changeRole = useChangeUserRole();
  const setEnabled = useSetUserEnabled();
  const report = { onError: (e: Error) => toast.error(e.message) };

  return (
    <TableRow>
      <TableCell className="font-medium">{user.displayName}</TableCell>
      <TableCell>{user.email}</TableCell>
      <TableCell>
        {editable && roles.data ? (
          <select
            aria-label={`Role of ${user.email}`}
            className="h-8 rounded-md border bg-background px-2 text-sm"
            value={user.role}
            disabled={changeRole.isPending}
            onChange={(event) =>
              changeRole.mutate(
                { id: user.id, role: event.target.value as User["role"] },
                {
                  ...report,
                  onSuccess: (updated) =>
                    toast.success(`${updated.email} is now ${roleLabel(updated.role)}.`),
                },
              )
            }
          >
            {roles.data.map((role) => (
              <option key={role.name} value={role.name}>
                {roleLabel(role.name)}
              </option>
            ))}
          </select>
        ) : (
          <Badge variant={user.role === "USER" ? "secondary" : "default"}>
            {roleLabel(user.role)}
          </Badge>
        )}
      </TableCell>
      <TableCell>
        <div className="flex items-center gap-2">
          <Badge variant={user.enabled ? "secondary" : "destructive"}>
            {user.enabled ? "Active" : "Disabled"}
          </Badge>
          {editable && (
            <Button
              variant="outline"
              size="sm"
              disabled={setEnabled.isPending}
              onClick={() => setEnabled.mutate({ id: user.id, enabled: !user.enabled }, report)}
            >
              {user.enabled ? "Disable" : "Enable"}
            </Button>
          )}
        </div>
      </TableCell>
      <TableCell className="text-right">{new Date(user.createdAt).toLocaleDateString()}</TableCell>
    </TableRow>
  );
}

function RolesCard() {
  const roles = useAdminRoles();
  return (
    <Card>
      <CardHeader>
        <CardTitle>Roles</CardTitle>
        <CardDescription>
          What each role may do (the roles and role_permissions tables). A changed role applies when
          the user logs in again.
        </CardDescription>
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
                <dt className="font-medium">{roleLabel(role.name)}</dt>
                <dd className="flex flex-wrap items-center gap-2 text-muted-foreground">
                  {role.description}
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
