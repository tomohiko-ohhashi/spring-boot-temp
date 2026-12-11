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

/** Web Push: the bell's notifications on this device, even while the app is closed. */
export function PushCard({ userId }: { userId: string }) {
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
          Push notifications
          {state.data?.on && <Badge variant="secondary">On for this device</Badge>}
        </CardTitle>
        <CardDescription>
          Get your notifications on this device even when the app is closed. Turn it on in each
          browser you want them in; logging out turns it off.
        </CardDescription>
      </CardHeader>
      <CardContent className="flex flex-col gap-4">
        {key.isPending || state.isPending ? (
          <Skeleton className="h-9 w-40" />
        ) : key.isError || state.isError ? (
          <Alert variant="destructive">
            <AlertDescription>
              Could not check push notifications: {(key.error ?? state.error)?.message}
            </AlertDescription>
          </Alert>
        ) : !key.data ? (
          <Alert>
            <AlertDescription>Push notifications are not set up on this server.</AlertDescription>
          </Alert>
        ) : !state.data.supported ? (
          <Alert>
            <AlertDescription>
              This browser cannot get push notifications here. They need https (or localhost), and
              on iPhone and iPad the app added to the Home Screen.
            </AlertDescription>
          </Alert>
        ) : state.data.permission === "denied" ? (
          <Alert>
            <AlertDescription>
              Notifications are blocked for this site. Allow them in the browser&apos;s site
              settings, then come back here.
            </AlertDescription>
          </Alert>
        ) : state.data.on ? (
          <div className="flex flex-wrap gap-2">
            <Button
              variant="outline"
              disabled={test.isPending}
              onClick={() =>
                test.mutate(undefined, {
                  onSuccess: (devices) =>
                    toast.success(
                      `Sent to ${devices} ${devices === 1 ? "device" : "devices"}. It may take a few seconds.`,
                    ),
                  onError: (e) => toast.error(e.message),
                })
              }
            >
              Send a test
            </Button>
            <Button
              variant="outline"
              disabled={busy}
              onClick={() =>
                turnOff.mutate(undefined, {
                  onSuccess: () => toast.success("Push notifications are off for this device."),
                  onError: (e) => toast.error(e.message),
                })
              }
            >
              Turn off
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
                  onSuccess: () => toast.success("Push notifications are on for this device."),
                  onError: (e) => toast.error(e.message),
                },
              )
            }
          >
            Turn on
          </Button>
        )}
      </CardContent>
    </Card>
  );
}
