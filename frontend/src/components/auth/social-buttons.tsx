"use client";

import { LogInIcon } from "lucide-react";
import { buttonVariants } from "@/components/ui/button";
import { FieldSeparator } from "@/components/ui/field";
import { socialStartUrl, useSocialProviders } from "@/lib/queries";
import { safeNextPath } from "@/lib/redirect";
import { useHydrated } from "@/lib/use-hydrated";
import { useI18n } from "@/i18n/provider";

/**
 * "Continue with Google" and the like, for the social logins that are turned on (none: nothing is
 * shown). They are page loads to the backend, which sends the browser to the provider; a first
 * login there makes an account.
 */
export function SocialButtons() {
  const { m } = useI18n();
  const hydrated = useHydrated();
  const { data: providers } = useSocialProviders();
  if (!providers?.length) return null;
  const next = hydrated
    ? safeNextPath(new URLSearchParams(window.location.search).get("next"))
    : undefined;
  return (
    <>
      <FieldSeparator>{m.auth.login.or}</FieldSeparator>
      {providers.map((provider) => (
        <a
          key={provider.id}
          href={socialStartUrl(provider.id, next)}
          className={buttonVariants({ variant: "outline" })}
        >
          <LogInIcon aria-hidden />
          {m.auth.social.continueWith(provider.name)}
        </a>
      ))}
    </>
  );
}
