import { browserSupportsWebAuthn } from "@simplewebauthn/browser";
import type { Messages } from "@/i18n/messages";

/**
 * Why passkeys cannot be used on this page, or undefined when they can. Browsers refuse them on
 * an IP address (http://127.0.0.1) and on plain http other than localhost.
 */
export function passkeyBlocker(m: Messages): string | undefined {
  if (!browserSupportsWebAuthn()) return m.auth.passkey.unsupported;
  const host = window.location.hostname;
  if (/^[\d.]+$/.test(host) || host.includes(":")) {
    return m.auth.passkey.ipAddress(host);
  }
  if (!window.isSecureContext) return m.auth.passkey.needsHttps;
  return undefined;
}

/** The user closed the browser's passkey prompt; not worth an error message. */
export function isPasskeyCancel(error: unknown): boolean {
  return error instanceof Error && error.name === "NotAllowedError";
}
