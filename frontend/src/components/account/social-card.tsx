"use client";

import { LinkIcon, LogInIcon, UnlinkIcon } from "lucide-react";
import { useEffect } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import {
  useLinkSocialLogin,
  useSocialLogins,
  useSocialProviders,
  useUnlinkSocialLogin,
} from "@/lib/queries";
import { useI18n } from "@/i18n/provider";
import { Section } from "./account-parts";

/**
 * Social logins (Google, GitHub, OpenID Connect): link one to log in with it, or unlink it. Not
 * shown when none is turned on. Linking leaves for the provider and comes back here with
 * ?social=linked or ?socialError=...
 */
export function SocialCard() {
  const { m, format } = useI18n();
  const t = m.account.social;
  const { data: providers } = useSocialProviders();
  const { data: linked } = useSocialLogins();
  const link = useLinkSocialLogin();
  const unlink = useUnlinkSocialLogin();

  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const error = params.get("socialError");
    if (params.get("social") === "linked") toast.success(t.linked);
    else if (error) toast.error(m.auth.social.errors[error] ?? m.auth.social.errors.failed);
    else return;
    // Once: a reload should not say it again.
    window.history.replaceState(window.history.state, "", window.location.pathname);
  }, [m, t]);

  if (!providers?.length) return null;

  return (
    <Section title={t.title} description={t.description}>
      {!linked ? (
        <Skeleton className="h-10" />
      ) : (
        <ul className="flex flex-col divide-y" aria-label={t.title}>
          {providers.map((provider) => {
            const login = linked.find((l) => l.provider === provider.id);
            return (
              <li key={provider.id} className="flex items-center gap-3 py-3 text-sm">
                <LogInIcon className="text-muted-foreground size-5 shrink-0" aria-hidden />
                <div className="flex min-w-0 flex-1 flex-col">
                  <span className="font-medium">{provider.name}</span>
                  <span className="text-muted-foreground truncate">
                    {login
                      ? t.linkedAs(login.email, format.dateTime(login.lastUsedAt))
                      : t.notLinked}
                  </span>
                </div>
                {login ? (
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={unlink.isPending}
                    onClick={() =>
                      unlink.mutate(provider.id, {
                        onSuccess: () => toast.success(t.unlinked(provider.name)),
                        onError: (e) => toast.error(e.message),
                      })
                    }
                  >
                    <UnlinkIcon aria-hidden />
                    {t.unlink}
                  </Button>
                ) : (
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={link.isPending}
                    onClick={() =>
                      link.mutate(provider.id, { onError: (e) => toast.error(e.message) })
                    }
                  >
                    <LinkIcon aria-hidden />
                    {link.isPending && link.variables === provider.id ? t.linking : t.link}
                  </Button>
                )}
              </li>
            );
          })}
        </ul>
      )}
    </Section>
  );
}
