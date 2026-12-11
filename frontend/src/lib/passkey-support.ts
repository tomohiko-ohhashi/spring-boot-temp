import { browserSupportsWebAuthn } from "@simplewebauthn/browser";

/**
 * Why passkeys cannot be used on this page, or undefined when they can. Browsers refuse them on
 * an IP address (http://127.0.0.1) and on plain http other than localhost.
 */
export function passkeyBlocker(): string | undefined {
  if (!browserSupportsWebAuthn()) return "This browser does not support passkeys.";
  const host = window.location.hostname;
  if (/^[\d.]+$/.test(host) || host.includes(":")) {
    return `Passkeys do not work on an IP address. Open this page at localhost or your domain instead of ${host}.`;
  }
  if (!window.isSecureContext) return "Passkeys need HTTPS.";
  return undefined;
}

/** The user closed the browser's passkey prompt; not worth an error message. */
export function isPasskeyCancel(error: unknown): boolean {
  return error instanceof Error && error.name === "NotAllowedError";
}
