"use client";

import { BellRingIcon } from "lucide-react";
import { toast } from "sonner";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import {
  usePushKey,
  usePushState,
  useSendTestPush,
  useTurnOffPush,
  useTurnOnPush,
} from "@/lib/queries";
import { useI18n } from "@/i18n/provider";
import { PushBlockedError } from "@/lib/push";

/** Web Push: the bell's notifications on this device, even while the app is closed. */
export function PushCard({ userId }: { userId: string }) {
  const { m } = useI18n();
  const t = m.account.push;
  const key = usePushKey();
  const state = usePushState(userId);
  const turnOn = useTurnOnPush();
  const turnOff = useTurnOffPush();
  const test = useSendTestPush();
  const busy = turnOn.isPending || turnOff.isPending;

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <BellRingIcon className="size-5" aria-hidden />
          {t.title}
          {state.data?.on && <Badge variant="secondary">{t.onHere}</Badge>}
        </CardTitle>
        <CardDescription>{t.description}</CardDescription>
      </CardHeader>
      <CardContent className="flex flex-col gap-4">
        {key.isPending || state.isPending ? (
          <Skeleton className="h-9 w-40" />
        ) : key.isError || state.isError ? (
          <Alert variant="destructive">
            <AlertDescription>
              {t.checkFailed((key.error ?? state.error)?.message ?? "")}
            </AlertDescription>
          </Alert>
        ) : !key.data ? (
          <Alert>
            <AlertDescription>{t.notSetUp}</AlertDescription>
          </Alert>
        ) : !state.data.supported ? (
          <Alert>
            <AlertDescription>{t.unsupported}</AlertDescription>
          </Alert>
        ) : state.data.permission === "denied" ? (
          <Alert>
            <AlertDescription>{t.blocked}</AlertDescription>
          </Alert>
        ) : state.data.on ? (
          <div className="flex flex-wrap gap-2">
            <Button
              variant="outline"
              disabled={test.isPending}
              onClick={() =>
                test.mutate(undefined, {
                  onSuccess: (devices) => toast.success(t.sent(devices)),
                  onError: (e) => toast.error(e.message),
                })
              }
            >
              {t.sendTest}
            </Button>
            <Button
              variant="outline"
              disabled={busy}
              onClick={() =>
                turnOff.mutate(undefined, {
                  onSuccess: () => toast.success(t.turnedOff),
                  onError: (e) => toast.error(e.message),
                })
              }
            >
              {t.turnOff}
            </Button>
          </div>
        ) : (
          <Button
            className="self-start"
            disabled={busy}
            onClick={() =>
              turnOn.mutate(
                { serverKey: key.data!, userId },
                {
                  onSuccess: () => toast.success(t.turnedOn),
                  onError: (e) =>
                    toast.error(e instanceof PushBlockedError ? t.blocked : e.message),
                },
              )
            }
          >
            {t.turnOn}
          </Button>
        )}
      </CardContent>
    </Card>
  );
}
