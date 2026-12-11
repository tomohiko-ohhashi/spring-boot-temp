"use client";
import type { Route } from "next";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { LogOutIcon } from "lucide-react";
import { VerifyEmailBanner } from "@/components/account/verify-email-banner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { useCurrentUser, useLogout } from "@/lib/queries";
import { adminSections } from "@/lib/permissions";
import { roleLabel } from "@/lib/roles";
import { cn } from "@/lib/utils";

/** Header + auth gate for every page under (app). The backend still authorizes each call. */
export function AppShell({ children }: { children: ReactNode }) {
  const router = useRouter();
  const pathname = usePathname();
  const { data: user, isPending } = useCurrentUser();
  const logout = useLogout();

  useEffect(() => {
    if (!isPending && user === null) {
      router.replace(`/login?next=${encodeURIComponent(pathname)}` as Route);
    }
  }, [isPending, user, pathname, router]);

  const admin = adminSections(user);
  const nav = [
    { href: "/notes" as const, area: "/notes", label: "Notes", show: true },
    { href: "/shop" as const, area: "/shop", label: "Shop", show: true },
    // Opens the first admin screen the user may see.
    { href: admin[0]?.href ?? "/admin", area: "/admin", label: "Admin", show: admin.length > 0 },
  ];

  return (
    <div className="min-h-dvh">
      <header className="border-b">
        <div className="mx-auto flex h-14 max-w-5xl items-center gap-6 px-6">
          <Link href="/" className="font-semibold">
            App
          </Link>
          <nav className="flex gap-4 text-sm">
            {nav
              .filter((item) => item.show)
              .map((item) => (
                <Link
                  key={item.area}
                  href={item.href}
                  className={cn(
                    "text-muted-foreground transition-colors hover:text-foreground",
                    pathname.startsWith(item.area) && "text-foreground",
                  )}
                >
                  {item.label}
                </Link>
              ))}
          </nav>
          <div className="ml-auto flex items-center gap-3 text-sm">
            {user ? (
              <>
                <Link
                  href="/account"
                  className={cn(
                    "text-muted-foreground transition-colors hover:text-foreground",
                    pathname.startsWith("/account") && "text-foreground",
                  )}
                >
                  {user.displayName}
                </Link>
                {user.role !== "USER" && <Badge variant="secondary">{roleLabel(user.role)}</Badge>}
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() =>
                    logout.mutate(undefined, { onSettled: () => router.replace("/login") })
                  }
                >
                  <LogOutIcon data-icon="inline-start" />
                  Log out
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
