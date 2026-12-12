"use client";

import { LaptopIcon } from "lucide-react";
import { toast } from "sonner";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { useEndOtherSessions, useEndSession, useSessions } from "@/lib/queries";
import { describeUserAgent } from "@/lib/user-agent";
import { useI18n } from "@/i18n/provider";

/** Where the user is logged in, with a way to log out a lost or shared device. */
export function DevicesCard() {
  const { m, format } = useI18n();
  const t = m.account.devices;
  const sessions = useSessions();
  const end = useEndSession();
  const endOthers = useEndOtherSessions();
  const others = sessions.data?.filter((session) => !session.current).length ?? 0;

  return (
    <Card>
      <CardHeader>
        <CardTitle>{t.title}</CardTitle>
        <CardDescription>{t.description}</CardDescription>
      </CardHeader>
      <CardContent className="flex flex-col gap-4">
        {sessions.isPending ? (
          <Skeleton className="h-16" />
        ) : sessions.isError ? (
          <Alert variant="destructive">
            <AlertDescription>{t.loadFailed(sessions.error.message)}</AlertDescription>
          </Alert>
        ) : (
          <ul className="flex flex-col divide-y" aria-label={t.title}>
            {sessions.data.map((session) => (
              <li key={session.id} className="flex items-center gap-3 py-3">
                <LaptopIcon className="size-5 shrink-0 text-muted-foreground" aria-hidden />
                <div className="flex min-w-0 flex-1 flex-col text-sm">
                  <span className="flex items-center gap-2 font-medium">
                    {describeUserAgent(session.userAgent, t)}
                    {session.current && <Badge variant="secondary">{t.thisDevice}</Badge>}
                  </span>
                  <span className="truncate text-muted-foreground">
                    {session.ipAddress ?? t.unknownAddress} ·{" "}
                    {t.active(format.dateTime(session.lastActiveAt))}
                  </span>
                </div>
                {!session.current && (
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={end.isPending}
                    onClick={() =>
                      end.mutate(session.id, {
                        onSuccess: () => toast.success(t.loggedOut),
                        onError: (e) => toast.error(e.message),
                      })
                    }
                  >
                    {m.common.logOut}
                  </Button>
                )}
              </li>
            ))}
          </ul>
        )}
        {others > 0 && (
          <Button
            variant="outline"
            className="self-start"
            disabled={endOthers.isPending}
            onClick={() =>
              endOthers.mutate(undefined, {
                onSuccess: () => toast.success(t.othersLoggedOut),
                onError: (e) => toast.error(e.message),
              })
            }
          >
            {t.logOutOthers}
          </Button>
        )}
      </CardContent>
    </Card>
  );
}
