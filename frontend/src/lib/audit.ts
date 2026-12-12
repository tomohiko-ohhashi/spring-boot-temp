import type { components } from "./api/schema";
import { zAuditEventResponse } from "./api/zod.gen";

export type AuditEvent = components["schemas"]["AuditEventResponse"];
export type AuditAction = AuditEvent["action"];

/** Every action, in the backend's order (AuditAction.java), for the filter. */
export const AUDIT_ACTIONS: readonly AuditAction[] = zAuditEventResponse.shape.action.options;

/**
 * The action's name on screen: from the page's messages (m.admin.audit.actions) when it has one,
 * else spelled out from the constant, "USER_ROLE_CHANGED" → "User role changed". So a new action
 * in AuditAction.java shows up readable before anyone translates it.
 */
export function actionLabel(
  action: AuditAction,
  names: Partial<Record<string, string>> = {},
): string {
  const name = names[action];
  if (name) return name;
  const words = action.toLowerCase().replaceAll("_", " ");
  return words.charAt(0).toUpperCase() + words.slice(1);
}

/**
 * Details as short "key: value" lines; a change {from, to} reads "price: 1200 → 1500". Values are
 * whatever the backend put there, so anything unexpected is shown as JSON rather than dropped.
 */
export function describeDetails(details: Record<string, unknown>): string[] {
  return Object.entries(details).map(([key, value]) => `${key}: ${describeValue(value)}`);
}

function describeValue(value: unknown): string {
  if (value && typeof value === "object" && "from" in value && "to" in value) {
    return `${describeValue(value.from)} → ${describeValue(value.to)}`;
  }
  return typeof value === "string" ? value : JSON.stringify(value);
}

/**
 * The date inputs as instants: from the start of `from` to the end of `to`, in the browser's time
 * zone. Empty inputs mean no limit.
 */
export function dateRange(from: string, to: string): { from?: string; to?: string } {
  const range: { from?: string; to?: string } = {};
  if (from) range.from = new Date(`${from}T00:00:00`).toISOString();
  if (to) {
    const end = new Date(`${to}T00:00:00`);
    end.setDate(end.getDate() + 1);
    range.to = end.toISOString();
  }
  return range;
}
