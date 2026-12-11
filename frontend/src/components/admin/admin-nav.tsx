"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useCurrentUser } from "@/lib/queries";
import { adminSections } from "@/lib/permissions";
import { cn } from "@/lib/utils";

/** Tabs for the admin screens this user may open. */
export function AdminNav() {
  const pathname = usePathname();
  const { data: user } = useCurrentUser();
  const sections = adminSections(user);
  if (sections.length < 2) return null;
  return (
    <nav aria-label="Admin" className="flex gap-1 border-b text-sm">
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
          {section.label}
        </Link>
      ))}
    </nav>
  );
}
