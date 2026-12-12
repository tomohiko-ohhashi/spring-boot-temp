import { describe, expect, it } from "vitest";
import { base64UrlToBytes, madeWithKey, toRequest } from "./push";

// RFC 8291, appendix A: a browser's public key and authentication secret.
const BROWSER_KEY =
  "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
const AUTH = "BTBZMqHH6r4Tts7J_aSIgg";

function fakeSubscription(serverKey: string | null): PushSubscription {
  const keys: Record<string, ArrayBuffer> = {
    p256dh: base64UrlToBytes(BROWSER_KEY).buffer,
    auth: base64UrlToBytes(AUTH).buffer,
  };
  return {
    endpoint: "https://fcm.googleapis.com/fcm/send/abc",
    getKey: (name: string) => keys[name] ?? null,
    options: {
      applicationServerKey: serverKey ? base64UrlToBytes(serverKey).buffer : null,
      userVisibleOnly: true,
    },
  } as unknown as PushSubscription;
}

describe("push", () => {
  it("decodes base64url without padding", () => {
    expect(base64UrlToBytes(BROWSER_KEY)).toHaveLength(65);
    expect(base64UrlToBytes(AUTH)).toHaveLength(16);
    expect([...base64UrlToBytes("-_8")]).toEqual([0xfb, 0xff]);
  });

  it("sends the keys the way the backend reads them", () => {
    expect(toRequest(fakeSubscription(null))).toEqual({
      endpoint: "https://fcm.googleapis.com/fcm/send/abc",
      p256dh: BROWSER_KEY,
      auth: AUTH,
    });
  });

  it("tells whether a subscription was made with the current server key", () => {
    expect(madeWithKey(fakeSubscription(BROWSER_KEY), BROWSER_KEY)).toBe(true);
    expect(madeWithKey(fakeSubscription(BROWSER_KEY), "BAAA")).toBe(false);
    expect(madeWithKey(fakeSubscription(null), BROWSER_KEY)).toBe(false);
  });
});
