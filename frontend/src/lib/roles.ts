import type { User } from "./queries";

/** "SUPPORT" → "Support". */
export function roleLabel(role: User["role"]): string {
  return role.charAt(0) + role.slice(1).toLowerCase();
}
