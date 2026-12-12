"use client";

import Link from "@/components/link";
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
import { localeNames } from "@/i18n/config";
import { describeUserAgent } from "@/lib/user-agent";
import { useI18n } from "@/i18n/provider";

/**
 * One user for support work: who they are, where they are logged in, and the two fixes an admin
 * may apply. There is deliberately no "set password": the user picks one through a reset email.
 */
export function AdminUserDetail() {
  const { id } = useParams<{ id: string }>();
  const { m, format } = useI18n();
  const t = m.admin.user;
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
            ? t.notFound
            : status === 403
              ? m.admin.users.forbidden
              : detail.error.message}
        </AlertDescription>
      </Alert>
    );
  }

  const { user, mfaEnabled, sessions } = detail.data;
  const rows: [string, string][] = [
    [m.auth.email, user.email],
    [t.emailConfirmed, user.emailVerified ? t.yes : t.notYet],
    [m.admin.role, roleLabel(user.role, m)],
    [m.admin.status, user.enabled ? m.admin.active : m.admin.disabled],
    [t.twoFactor, mfaEnabled ? t.on : t.off],
    [m.account.language.title, localeNames[user.locale]],
    [t.joined, format.dateTime(user.createdAt)],
    [m.admin.users.lastLogin, user.lastLoginAt ? format.dateTime(user.lastLoginAt) : m.admin.never],
  ];

  return (
    <div className="flex max-w-2xl flex-col gap-6">
      <Link
        href="/admin"
        className="flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground"
      >
        <ArrowLeftIcon className="size-4" aria-hidden />
        {m.admin.sections.users}
      </Link>
      <h1 className="flex items-center gap-3 text-2xl font-semibold tracking-tight">
        {user.displayName}
        {!user.enabled && <Badge variant="destructive">{m.admin.disabled}</Badge>}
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
              {t.auditLog}
            </Link>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>{m.account.devices.title}</CardTitle>
          <CardDescription>{t.devicesText}</CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          {sessions.length === 0 ? (
            <p className="text-sm text-muted-foreground">{t.notLoggedIn}</p>
          ) : (
            <ul className="flex flex-col divide-y" aria-label={m.account.devices.title}>
              {sessions.map((session) => (
                <li key={session.id} className="flex items-center gap-3 py-3 text-sm">
                  <LaptopIcon className="size-5 shrink-0 text-muted-foreground" aria-hidden />
                  <div className="flex min-w-0 flex-col">
                    <span className="font-medium">
                      {describeUserAgent(session.userAgent, m.account.devices)}
                    </span>
                    <span className="truncate text-muted-foreground">
                      {session.ipAddress ?? m.account.devices.unknownAddress} ·{" "}
                      {m.account.devices.active(format.dateTime(session.lastActiveAt))}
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
                  onSuccess: () => toast.success(t.loggedOut(user.email)),
                  onError: (e) => toast.error(e.message),
                })
              }
            >
              {t.logOutEverywhere}
            </Button>
          )}
        </CardContent>
      </Card>

      {actionable && (
        <Card>
          <CardHeader>
            <CardTitle>{m.auth.password}</CardTitle>
            <CardDescription>{t.passwordText}</CardDescription>
          </CardHeader>
          <CardContent>
            <Button
              variant="outline"
              disabled={sendReset.isPending || !user.enabled}
              onClick={() =>
                sendReset.mutate(id, {
                  onSuccess: () => toast.success(t.resetSent(user.email)),
                  onError: (e) => toast.error(e.message),
                })
              }
            >
              {t.sendReset}
            </Button>
          </CardContent>
        </Card>
      )}

      {actionable && mfaEnabled && (
        <Card>
          <CardHeader>
            <CardTitle>{m.account.mfa.title}</CardTitle>
            <CardDescription>{t.mfaText}</CardDescription>
          </CardHeader>
          <CardContent>
            <Button
              variant="outline"
              disabled={turnOffMfa.isPending}
              onClick={() =>
                turnOffMfa.mutate(id, {
                  onSuccess: () => toast.success(t.mfaOff(user.email)),
                  onError: (e) => toast.error(e.message),
                })
              }
            >
              {t.turnOffMfa}
            </Button>
          </CardContent>
        </Card>
      )}
    </div>
  );
}
