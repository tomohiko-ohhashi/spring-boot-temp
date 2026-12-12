// Web Push in the browser: the service worker (public/sw.js), this browser's subscription at its
// push service, and which user turned it on here. The backend stores the subscription and sends
// to it (see the push package in the backend).

const SERVICE_WORKER = "/sw.js";
/** The user who turned push on in this browser, so it is never carried over to someone else. */
const OWNER_KEY = "push-owner";

/** Push needs a service worker, the Push API and a secure context (https, or localhost). */
export function pushSupported(): boolean {
  return (
    typeof window !== "undefined" &&
    window.isSecureContext &&
    "serviceWorker" in navigator &&
    "PushManager" in window &&
    "Notification" in window
  );
}

/** The decoded bytes of a base64url string (the server's key). */
export function base64UrlToBytes(text: string): Uint8Array<ArrayBuffer> {
  const base64 = text.replace(/-/g, "+").replace(/_/g, "/");
  const binary = atob(base64 + "=".repeat((4 - (base64.length % 4)) % 4));
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

function bytesToBase64Url(buffer: ArrayBuffer | null): string {
  if (!buffer) return "";
  let binary = "";
  for (const byte of new Uint8Array(buffer)) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

/** The body the backend's PUT /api/push/subscription takes. */
export function toRequest(subscription: PushSubscription) {
  return {
    endpoint: subscription.endpoint,
    p256dh: bytesToBase64Url(subscription.getKey("p256dh")),
    auth: bytesToBase64Url(subscription.getKey("auth")),
  };
}

/** Whether a subscription was made with this server key (it changes when the key is replaced). */
export function madeWithKey(subscription: PushSubscription, serverKey: string): boolean {
  const used = subscription.options.applicationServerKey;
  return !!used && bytesToBase64Url(used) === serverKey;
}

async function registration(): Promise<ServiceWorkerRegistration> {
  await navigator.serviceWorker.register(SERVICE_WORKER, { scope: "/" });
  return navigator.serviceWorker.ready;
}

/** This browser's subscription, without registering anything if there is none. */
export async function currentSubscription(): Promise<PushSubscription | null> {
  if (!pushSupported()) return null;
  const existing = await navigator.serviceWorker.getRegistration("/");
  return existing ? existing.pushManager.getSubscription() : null;
}

/** The user (or the browser's settings) said no to notifications for this site. */
export class PushBlockedError extends Error {
  constructor() {
    super("Notifications are blocked for this site in the browser settings.");
    this.name = "PushBlockedError";
  }
}

/** Asks for permission (if not given yet) and subscribes this browser for `userId`. */
export async function subscribe(serverKey: string, userId: string): Promise<PushSubscription> {
  if ((await Notification.requestPermission()) !== "granted") {
    throw new PushBlockedError();
  }
  const pushManager = (await registration()).pushManager;
  const old = await pushManager.getSubscription();
  if (old && !madeWithKey(old, serverKey)) await old.unsubscribe();
  const subscription = await pushManager.subscribe({
    userVisibleOnly: true, // every push shows a notification (browsers require it)
    applicationServerKey: base64UrlToBytes(serverKey),
  });
  localStorage.setItem(OWNER_KEY, userId);
  return subscription;
}

/** Unsubscribes this browser at its push service. Returns the endpoint it had, if any. */
export async function unsubscribeBrowser(): Promise<string | null> {
  const subscription = await currentSubscription().catch(() => null);
  localStorage.removeItem(OWNER_KEY);
  if (!subscription) return null;
  await subscription.unsubscribe().catch(() => false);
  return subscription.endpoint;
}

/** Whether `userId` is the one who turned push on in this browser. */
export function ownedBy(userId: string): boolean {
  return localStorage.getItem(OWNER_KEY) === userId;
}
