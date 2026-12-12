"use client";

import Link from "@/components/link";
import { usePathname } from "next/navigation";
import { Suspense, useEffect, type ReactNode } from "react";
import { BellIcon, LogOutIcon } from "lucide-react";
import { VerifyEmailBanner } from "@/components/account/verify-email-banner";
import { TermsDialog } from "@/components/legal/terms-dialog";
import { ThemeToggle } from "@/components/layout/theme-toggle";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { useI18n } from "@/i18n/provider";
import { switchLocale } from "@/i18n/switch-locale";
import type { AppPath } from "@/lib/routes";
import { useAppRouter } from "@/lib/use-app-router";
import { syncPushSubscription, useCurrentUser, useLogout, useUnreadCount } from "@/lib/queries";
import { adminSections } from "@/lib/permissions";
import { roleLabel } from "@/lib/roles";
import { cn } from "@/lib/utils";

/**
 * Header + auth gate for every page under (app). The backend still authorizes each call.
 *
 * Everything that reads the URL (usePathname) sits in its own Suspense boundary: on a dynamic
 * route such as /admin/users/[id] the path is only known at request time, and Next.js prerenders
 * the rest of the shell around it.
 */
export function AppShell({ children }: { children: ReactNode }) {
  const { m, locale } = useI18n();
  const router = useAppRouter();
  const { data: user, isPending } = useCurrentUser();
  const logout = useLogout();

  const logOut = () => logout.mutate(undefined, { onSettled: () => router.replace("/login") });

  // Keep this browser's push subscription in step with the server (see syncPushSubscription).
  const userId = user?.id;
  useEffect(() => {
    if (userId) syncPushSubscription(userId).catch(() => {});
  }, [userId]);

  // The account's language wins over this browser's: right after logging in, or when it was
  // changed on another device, switch to it (once; the cookie then matches).
  const userLocale = user?.locale;
  useEffect(() => {
    if (userLocale && userLocale !== locale) switchLocale(userLocale);
  }, [userLocale, locale]);

  const admin = adminSections(user);
  const nav: NavItem[] = [
    { href: "/notes", area: "/notes", label: m.shell.nav.notes, show: true },
    { href: "/shop", area: "/shop", label: m.shell.nav.shop, show: true },
    // The GraphQL study sample; remove this line and src/app/[lang]/(app)/graphql if you do not need it.
    { href: "/graphql", area: "/graphql", label: m.shell.nav.graphql, show: true },
    // Opens the first admin screen the user may see.
    {
      href: admin[0]?.href ?? "/admin",
      area: "/admin",
      label: m.shell.nav.admin,
      show: admin.length > 0,
    },
  ];

  return (
    <div className="min-h-dvh">
      <Suspense fallback={null}>
        <LoginRedirect loggedOut={!isPending && user === null} />
      </Suspense>
      <TermsDialog loggedIn={!!user} onLogOut={logOut} />
      <header className="border-b">
        <div className="mx-auto flex h-14 max-w-5xl items-center gap-6 px-6">
          <Link href="/" className="font-semibold">
            {m.common.appName}
          </Link>
          <Suspense fallback={<Nav items={nav} pathname="" />}>
            <CurrentNav items={nav} />
          </Suspense>
          <div className="ml-auto flex items-center gap-3 text-sm">
            <ThemeToggle />
            {user ? (
              <>
                <Suspense
                  fallback={<NavLink href="/account" label={user.displayName} active={false} />}
                >
                  <CurrentNavLink href="/account" area="/account" label={user.displayName} />
                </Suspense>
                {user.role !== "USER" && (
                  <Badge variant="secondary">{roleLabel(user.role, m)}</Badge>
                )}
                <NotificationBell />
                <Button variant="ghost" size="sm" onClick={logOut}>
                  <LogOutIcon data-icon="inline-start" />
                  {m.common.logOut}
                </Button>
              </>
            ) : (
              <Skeleton className="h-5 w-32" />
            )}
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-5xl px-6 py-8">
        {/*
          Always render children, so Next.js can prerender and validate every page for instant
          navigation (dropping them breaks that check). The page stays hidden until the user is
          known, and the effect above sends a logged-out visitor to /login.
        */}
        <div hidden={!user}>
          {user && <VerifyEmailBanner user={user} />}
          {children}
        </div>
        {!user && <Skeleton className="h-48" />}
      </main>
    </div>
  );
}

type NavItem = { href: AppPath; area: string; label: string; show: boolean };

/** Opens /notifications; the dot shows how many are unread. */
function NotificationBell() {
  const { m } = useI18n();
  const { data: unread = 0 } = useUnreadCount(true);
  const label = unread > 0 ? m.shell.notificationsUnread(unread) : m.shell.notifications;
  return (
    <Link
      href="/notifications"
      aria-label={label}
      title={label}
      className="relative rounded-md p-1.5 text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
    >
      <BellIcon className="size-4" />
      {unread > 0 && (
        <span className="absolute -top-0.5 -right-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-primary px-1 text-[10px] leading-none font-medium text-primary-foreground">
          {unread > 99 ? "99+" : unread}
        </span>
      )}
    </Link>
  );
}

/** Sends a logged-out visitor to /login, remembering where they were. */
function LoginRedirect({ loggedOut }: { loggedOut: boolean }) {
  const router = useAppRouter();
  const pathname = usePathname();
  useEffect(() => {
    if (loggedOut) {
      router.replace(`/login?next=${encodeURIComponent(pathname)}`);
    }
  }, [loggedOut, pathname, router]);
  return null;
}

function CurrentNav({ items }: { items: NavItem[] }) {
  return <Nav items={items} pathname={usePathname()} />;
}

function Nav({ items, pathname }: { items: NavItem[]; pathname: string }) {
  return (
    <nav className="flex gap-4 text-sm">
      {items
        .filter((item) => item.show)
        .map((item) => (
          <NavLink
            key={item.area}
            href={item.href}
            label={item.label}
            active={pathname.startsWith(item.area)}
          />
        ))}
    </nav>
  );
}

function CurrentNavLink({ href, area, label }: { href: AppPath; area: string; label: string }) {
  return <NavLink href={href} label={label} active={usePathname().startsWith(area)} />;
}

function NavLink({ href, label, active }: { href: AppPath; label: string; active: boolean }) {
  return (
    <Link
      href={href}
      className={cn(
        "text-muted-foreground transition-colors hover:text-foreground",
        active && "text-foreground",
      )}
    >
      {label}
    </Link>
  );
}
