"use client";

import Link from "@/components/link";
import { usePathname } from "next/navigation";
import { Suspense } from "react";
import { useI18n } from "@/i18n/provider";
import { useCurrentUser } from "@/lib/queries";
import { adminSections } from "@/lib/permissions";
import { cn } from "@/lib/utils";

/**
 * Tabs for the admin screens this user may open. The current tab comes from the URL, which a
 * dynamic route such as /admin/users/[id] only knows at request time, hence the Suspense.
 */
export function AdminNav() {
  return (
    <Suspense fallback={<AdminTabs pathname="" />}>
      <CurrentAdminTabs />
    </Suspense>
  );
}

function CurrentAdminTabs() {
  return <AdminTabs pathname={usePathname()} />;
}

function AdminTabs({ pathname }: { pathname: string }) {
  const { m } = useI18n();
  const { data: user } = useCurrentUser();
  const sections = adminSections(user);
  if (sections.length < 2) return null;
  return (
    <nav aria-label={m.shell.nav.admin} className="flex gap-1 border-b text-sm">
      {sections.map((section) => (
        <Link
          key={section.href}
          href={section.href}
          aria-current={pathname === section.href ? "page" : undefined}
          className={cn(
            "-mb-px border-b-2 border-transparent px-3 py-2 text-muted-foreground hover:text-foreground",
            pathname === section.href && "border-foreground text-foreground",
          )}
        >
          {m.admin.sections[section.name]}
        </Link>
      ))}
    </nav>
  );
}
