import type { Messages } from "@/i18n/messages";

/** The role's name in the page's language; a role without a translation: "SUPPORT" → "Support". */
export function roleLabel(role: string, m: Messages): string {
  return m.common.roles[role] ?? role.charAt(0) + role.slice(1).toLowerCase();
}
