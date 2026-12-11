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
