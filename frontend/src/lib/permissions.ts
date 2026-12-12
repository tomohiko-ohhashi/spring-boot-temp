import type { components } from "./api/schema";
import type { Messages } from "@/i18n/messages";
import type { AppPath } from "./routes";

export type Permission = components["schemas"]["UserResponse"]["permissions"][number];

/**
 * Whether the user's role has the permission. Only for hiding what would fail anyway: the backend
 * checks every call.
 */
export function can(
  user: { permissions: readonly Permission[] } | null | undefined,
  permission: Permission,
): boolean {
  return !!user?.permissions.includes(permission);
}

// name: its tab's label in the admin messages (m.admin.sections).
const ADMIN_SECTIONS = [
  { href: "/admin" as const, name: "users", permission: "USER_READ" },
  { href: "/admin/products" as const, name: "products", permission: "PRODUCT_WRITE" },
  { href: "/admin/notices" as const, name: "notices", permission: "NOTICE_SEND" },
  { href: "/admin/audit" as const, name: "audit", permission: "AUDIT_READ" },
  { href: "/admin/settings" as const, name: "settings", permission: "SETTINGS_WRITE" },
] satisfies {
  href: AppPath;
  name: keyof Messages["admin"]["sections"];
  permission: Permission;
}[];

/** The admin screens the user may open, in menu order. Empty means no Admin menu at all. */
export function adminSections(user: { permissions: readonly Permission[] } | null | undefined) {
  return ADMIN_SECTIONS.filter((section) => can(user, section.permission));
}
