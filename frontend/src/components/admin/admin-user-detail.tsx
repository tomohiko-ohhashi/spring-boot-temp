"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { ArrowLeftIcon, LaptopIcon, ScrollTextIcon } from "lucide-react";
import { toast } from "sonner";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { ApiError } from "@/lib/api/problem";
import { can } from "@/lib/permissions";
import {
  useAdminUser,
  useCurrentUser,
  useEndUserSessions,
  useSendPasswordReset,
  useTurnOffUserMfa,
} from "@/lib/queries";
import { roleLabel } from "@/lib/roles";
import { describeUserAgent } from "@/lib/user-agent";

/**
 * One user for support work: who they are, where they are logged in, and the two fixes an admin
 * may apply. There is deliberately no "set password": the user picks one through a reset email.
 */
export function AdminUserDetail() {
  const { id } = useParams<{ id: string }>();
  const detail = useAdminUser(id);
  const { data: me } = useCurrentUser();
  const endSessions = useEndUserSessions();
  const sendReset = useSendPasswordReset();
  const turnOffMfa = useTurnOffUserMfa();
  const actionable = can(me, "USER_WRITE") && me?.id !== id;

  if (detail.isPending) return <Skeleton className="h-64" />;
  if (detail.isError) {
    const status = detail.error instanceof ApiError ? detail.error.status : 0;
    return (
      <Alert variant="destructive">
        <AlertDescription>
          {status === 404
            ? "This user does not exist."
            : status === 403
              ? "You do not have permission to see users."
              : detail.error.message}
        </AlertDescription>
      </Alert>
    );
  }

  const { user, mfaEnabled, sessions } = detail.data;
  const rows: [string, string][] = [
    ["Email", user.email],
    ["Email confirmed", user.emailVerified ? "Yes" : "Not yet"],
    ["Role", roleLabel(user.role)],
    ["Status", user.enabled ? "Active" : "Disabled"],
    ["Two-factor", mfaEnabled ? "On" : "Off"],
    ["Joined", new Date(user.createdAt).toLocaleString()],
    ["Last login", user.lastLoginAt ? new Date(user.lastLoginAt).toLocaleString() : "Never"],
  ];

  return (
    <div className="flex max-w-2xl flex-col gap-6">
      <Link
        href="/admin"
        className="flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground"
      >
        <ArrowLeftIcon className="size-4" aria-hidden />
        Users
      </Link>
      <h1 className="flex items-center gap-3 text-2xl font-semibold tracking-tight">
        {user.displayName}
        {!user.enabled && <Badge variant="destructive">Disabled</Badge>}
      </h1>

      <Card>
        <CardContent>
          <dl className="grid gap-2 text-sm sm:grid-cols-[10rem_1fr]">
            {rows.map(([label, value]) => (
              <div key={label} className="contents">
                <dt className="text-muted-foreground">{label}</dt>
                <dd>{value}</dd>
              </div>
            ))}
          </dl>
          {can(me, "AUDIT_READ") && (
            <Link
              href={`/admin/audit?user=${user.id}`}
              className="mt-4 flex items-center gap-1 text-sm hover:underline"
            >
              <ScrollTextIcon className="size-4" aria-hidden />
              Audit log for this user
            </Link>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Devices</CardTitle>
          <CardDescription>Where this user is logged in now.</CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          {sessions.length === 0 ? (
            <p className="text-sm text-muted-foreground">Not logged in anywhere.</p>
          ) : (
            <ul className="flex flex-col divide-y" aria-label="Devices">
              {sessions.map((session) => (
                <li key={session.id} className="flex items-center gap-3 py-3 text-sm">
                  <LaptopIcon className="size-5 shrink-0 text-muted-foreground" aria-hidden />
                  <div className="flex min-w-0 flex-col">
                    <span className="font-medium">{describeUserAgent(session.userAgent)}</span>
                    <span className="truncate text-muted-foreground">
                      {session.ipAddress ?? "Unknown address"} · active{" "}
                      {new Date(session.lastActiveAt).toLocaleString()}
                    </span>
                  </div>
                </li>
              ))}
            </ul>
          )}
          {actionable && sessions.length > 0 && (
            <Button
              variant="outline"
              className="self-start"
              disabled={endSessions.isPending}
              onClick={() =>
                endSessions.mutate(id, {
                  onSuccess: () => toast.success(`${user.email} was logged out everywhere.`),
                  onError: (e) => toast.error(e.message),
                })
              }
            >
              Log out everywhere
            </Button>
          )}
        </CardContent>
      </Card>

      {actionable && (
        <Card>
          <CardHeader>
            <CardTitle>Password</CardTitle>
            <CardDescription>
              Admins never set passwords. Send a reset link and the user chooses a new one.
            </CardDescription>
          </CardHeader>
          <CardContent>
            <Button
              variant="outline"
              disabled={sendReset.isPending || !user.enabled}
              onClick={() =>
                sendReset.mutate(id, {
                  onSuccess: () => toast.success(`A reset link was emailed to ${user.email}.`),
                  onError: (e) => toast.error(e.message),
                })
              }
            >
              Email a password reset link
            </Button>
          </CardContent>
        </Card>
      )}

      {actionable && mfaEnabled && (
        <Card>
          <CardHeader>
            <CardTitle>Two-factor authentication</CardTitle>
            <CardDescription>
              For a user who lost both their authenticator app and their backup codes. They are
              logged out and log in again with only their password.
            </CardDescription>
          </CardHeader>
          <CardContent>
            <Button
              variant="outline"
              disabled={turnOffMfa.isPending}
              onClick={() =>
                turnOffMfa.mutate(id, {
                  onSuccess: () =>
                    toast.success(`Two-factor authentication is off for ${user.email}.`),
                  onError: (e) => toast.error(e.message),
                })
              }
            >
              Turn off two-factor authentication
            </Button>
          </CardContent>
        </Card>
      )}
    </div>
  );
}
