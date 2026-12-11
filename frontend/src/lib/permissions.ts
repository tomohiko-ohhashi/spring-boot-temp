import type { components } from "./api/schema";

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

const ADMIN_SECTIONS = [
  { href: "/admin" as const, label: "Users", permission: "USER_READ" },
  { href: "/admin/products" as const, label: "Products", permission: "PRODUCT_WRITE" },
  { href: "/admin/notices" as const, label: "Notices", permission: "NOTICE_SEND" },
  { href: "/admin/audit" as const, label: "Audit log", permission: "AUDIT_READ" },
  { href: "/admin/settings" as const, label: "Settings", permission: "SETTINGS_WRITE" },
] satisfies { href: string; label: string; permission: Permission }[];

/** The admin screens the user may open, in menu order. Empty means no Admin menu at all. */
export function adminSections(user: { permissions: readonly Permission[] } | null | undefined) {
  return ADMIN_SECTIONS.filter((section) => can(user, section.permission));
}
