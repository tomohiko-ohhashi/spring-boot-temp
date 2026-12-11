import { afterEach, describe, expect, it, vi } from "vitest";
import { offerToSavePassword } from "./save-password";

describe("offerToSavePassword", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    delete (window as { PasswordCredential?: unknown }).PasswordCredential;
  });

  it("stores a password credential where the browser supports it", () => {
    const store = vi.fn().mockResolvedValue(undefined);
    vi.stubGlobal("navigator", { credentials: { store } });
    const PasswordCredential = vi.fn(function (this: object, data: object) {
      Object.assign(this, data);
    });
    Object.assign(window, { PasswordCredential });

    offerToSavePassword("a@example.com", "secret-password", "A");

    expect(store).toHaveBeenCalledWith(
      expect.objectContaining({ id: "a@example.com", password: "secret-password", name: "A" }),
    );
  });

  it("does nothing without the Credential Management API", () => {
    expect(() => offerToSavePassword("a@example.com", "secret-password")).not.toThrow();
  });
});
