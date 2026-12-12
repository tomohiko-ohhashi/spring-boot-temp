"use client";

import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "./api/client";
import { CSRF_HEADER, csrfToken } from "./api/csrf";
import { unwrap } from "./api/problem";
import { validate } from "./api/validation";
import * as v from "./api/zod.gen";
import type { components } from "./api/schema";
import type { Locale } from "@/i18n/config";
import { type CartProduct, withQuantity } from "./cart";
import {
  currentSubscription,
  madeWithKey,
  ownedBy,
  pushSupported,
  subscribe,
  toRequest,
  unsubscribeBrowser,
} from "./push";
import { type AuditAction, dateRange } from "./audit";
import {
  startAuthentication,
  startRegistration,
  type PublicKeyCredentialCreationOptionsJSON,
  type PublicKeyCredentialRequestOptionsJSON,
} from "@simplewebauthn/browser";

export type User = components["schemas"]["UserResponse"];
export type Note = components["schemas"]["NoteResponse"];
export type Product = components["schemas"]["ProductResponse"];
export type Cart = components["schemas"]["CartResponse"];
export type AdminProduct = components["schemas"]["ProductAdminResponse"];
export type ProductInput = components["schemas"]["ProductRequest"];
export type AppNotification = components["schemas"]["NotificationResponse"];
export type Attachment = components["schemas"]["AttachmentResponse"];
export type AdminSetting = components["schemas"]["SettingResponse"];
export type SocialProvider = components["schemas"]["SocialProviderResponse"];

export const queryKeys = {
  me: ["me"] as const,
  notes: ["notes"] as const,
  attachments: (noteId: string) => ["notes", noteId, "attachments"] as const,
  adminUsers: (filter: UserFilter, page: number) => ["admin", "users", filter, page] as const,
  adminUser: (id: string) => ["admin", "users", "detail", id] as const,
  adminRoles: ["admin", "roles"] as const,
  adminProducts: (q: string, page: number) => ["admin", "products", q, page] as const,
  auditEvents: (filter: AuditFilter) => ["admin", "audit-events", filter] as const,
  adminSettings: ["admin", "settings"] as const,
  publicSettings: ["settings", "public"] as const,
  cart: ["cart"] as const,
  exchangeRates: ["exchange-rates"] as const,
  sessions: ["account", "sessions"] as const,
  mfa: ["account", "mfa"] as const,
  passkeys: ["account", "passkeys"] as const,
  socialProviders: ["social", "providers"] as const,
  socialLogins: ["account", "social"] as const,
  terms: ["account", "terms"] as const,
  notifications: ["notifications"] as const,
  push: ["push"] as const,
  pushKey: ["push", "key"] as const,
  pushState: (userId: string) => ["push", "state", userId] as const,
  unreadCount: ["notifications", "unread-count"] as const,
};

/** The logged-in user. Resolves to null (not an error) when nobody is logged in. */
export function useCurrentUser() {
  return useQuery({
    queryKey: queryKeys.me,
    queryFn: async () => {
      const result = await api.GET("/api/auth/me");
      if (result.response.status === 401) return null;
      return unwrap(result);
    },
    staleTime: 60_000,
  });
}

export function useLogin() {
  const queryClient = useQueryClient();
  return useMutation({
    /** `code` is only for accounts with two-factor authentication (after mfa-required). */
    mutationFn: async (body: { email: string; password: string; code?: string }) => {
      validate(v.zLoginRequest, body);
      return unwrap(await api.POST("/api/auth/login", { body }));
    },
    onSuccess: (user) => queryClient.setQueryData(queryKeys.me, user),
  });
}

export function useRegister() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (body: {
      email: string;
      password: string;
      displayName: string;
      acceptTerms: boolean;
    }) => {
      validate(v.zRegisterRequest, body);
      return unwrap(await api.POST("/api/auth/register", { body }));
    },
    onSuccess: (user) => queryClient.setQueryData(queryKeys.me, user),
  });
}

export function useLogout() {
  const queryClient = useQueryClient();
  return useMutation({
    // Spring Security's logout endpoint (not in the OpenAPI document).
    mutationFn: async () => {
      // Stop push notifications in this browser: the next person to log in here must not get
      // them. (The backend also forgets the subscription when the session ends.)
      await unsubscribeBrowser().catch(() => null);
      const token = await csrfToken();
      await fetch("/api/auth/logout", {
        method: "POST",
        headers: token ? { [CSRF_HEADER]: token } : {},
      });
    },
    onSettled: () => queryClient.clear(),
  });
}

/** Notes, newest first, one cursor page at a time ("Load more"). */
/** The user's notes, newest first; with q, only the ones that match (each search is cached). */
export function useNotes(q = "") {
  return useInfiniteQuery({
    queryKey: [...queryKeys.notes, "list", q],
    queryFn: async ({ pageParam }) =>
      unwrap(
        await api.GET("/api/notes", {
          params: {
            query: { size: 10, q: q || undefined, ...(pageParam ? { cursor: pageParam } : {}) },
          },
        }),
      ),
    initialPageParam: "",
    getNextPageParam: (last) => last.nextCursor ?? undefined,
  });
}

function useInvalidateNotes() {
  const queryClient = useQueryClient();
  return () => queryClient.invalidateQueries({ queryKey: queryKeys.notes });
}

export function useCreateNote() {
  const invalidate = useInvalidateNotes();
  return useMutation({
    mutationFn: async (body: { title: string; body: string }) => {
      validate(v.zCreateNoteRequest, body);
      return unwrap(await api.POST("/api/notes", { body }));
    },
    onSuccess: invalidate,
  });
}

export function useUpdateNote() {
  const invalidate = useInvalidateNotes();
  return useMutation({
    mutationFn: async ({
      id,
      ...body
    }: {
      id: string;
      title: string;
      body: string;
      version: number;
    }) => {
      validate(v.zUpdateNoteRequest, body);
      return unwrap(await api.PUT("/api/notes/{id}", { params: { path: { id } }, body }));
    },
    onSettled: invalidate,
  });
}

export function useDeleteNote() {
  const invalidate = useInvalidateNotes();
  return useMutation({
    mutationFn: async (id: string) =>
      unwrap(await api.DELETE("/api/notes/{id}", { params: { path: { id } } })),
    onSuccess: invalidate,
  });
}

/** A note's attachments, with the limits the backend enforces (size, count, file types). */
export function useAttachments(noteId: string) {
  return useQuery({
    queryKey: queryKeys.attachments(noteId),
    queryFn: async () =>
      unwrap(await api.GET("/api/notes/{noteId}/attachments", { params: { path: { noteId } } })),
  });
}

/** Where the browser downloads (or, for images, shows) an attachment. */
export function attachmentUrl(noteId: string, id: string) {
  return `/api/notes/${encodeURIComponent(noteId)}/attachments/${encodeURIComponent(id)}`;
}

export function useUploadAttachment(noteId: string) {
  const invalidate = useInvalidateNotes();
  return useMutation({
    mutationFn: async (file: File) =>
      unwrap(
        await api.POST("/api/notes/{noteId}/attachments", {
          params: { path: { noteId } },
          // The generated type says string (binary); the real body is multipart form data.
          body: { file: "" },
          bodySerializer: () => {
            const form = new FormData();
            form.append("file", file);
            return form;
          },
        }),
      ),
    // The notes key is a prefix of the attachments key: this reloads the list and the count.
    onSettled: invalidate,
  });
}

export function useDeleteAttachment(noteId: string) {
  const invalidate = useInvalidateNotes();
  return useMutation({
    mutationFn: async (id: string) =>
      unwrap(
        await api.DELETE("/api/notes/{noteId}/attachments/{id}", {
          params: { path: { noteId, id } },
        }),
      ),
    // The notes key is a prefix of the attachments key: this reloads the list and the count.
    onSettled: invalidate,
  });
}

/** Filters of the admin user list; an empty field does not filter. */
export type UserFilter = { q: string; role: User["role"] | ""; enabled: "true" | "false" | "" };

export function useAdminUsers(filter: UserFilter, page: number) {
  return useQuery({
    queryKey: queryKeys.adminUsers(filter, page),
    queryFn: async () =>
      unwrap(
        await api.GET("/api/admin/users", {
          params: {
            query: {
              q: filter.q || undefined,
              role: filter.role || undefined,
              enabled: filter.enabled === "" ? undefined : filter.enabled === "true",
              page,
              size: 20,
            },
          },
        }),
      ),
    placeholderData: (previous) => previous,
  });
}

/** What the audit log is narrowed to; empty strings mean "any". */
export type AuditFilter = {
  action: AuditAction | "";
  user: string;
  email: string;
  from: string;
  to: string;
};

/** The audit log, newest first, a page at a time ("Load more"). */
export function useAuditEvents(filter: AuditFilter) {
  return useInfiniteQuery({
    queryKey: queryKeys.auditEvents(filter),
    queryFn: async ({ pageParam }) =>
      unwrap(
        await api.GET("/api/admin/audit-events", {
          params: {
            query: {
              action: filter.action || undefined,
              user: filter.user || undefined,
              email: filter.email || undefined,
              ...dateRange(filter.from, filter.to),
              size: 50,
              ...(pageParam ? { cursor: pageParam } : {}),
            },
          },
        }),
      ),
    initialPageParam: "",
    getNextPageParam: (last) => last.nextCursor ?? undefined,
  });
}

/** One user with their logged-in devices. */
export function useAdminUser(id: string) {
  return useQuery({
    queryKey: queryKeys.adminUser(id),
    queryFn: async () =>
      unwrap(await api.GET("/api/admin/users/{id}", { params: { path: { id } } })),
  });
}

/** Logs the user out on every device. */
export function useEndUserSessions() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (id: string) =>
      unwrap(await api.DELETE("/api/admin/users/{id}/sessions", { params: { path: { id } } })),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ["admin", "users"] }),
  });
}

/** Turns off two-factor authentication for a user who lost their app and backup codes. */
export function useTurnOffUserMfa() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (id: string) =>
      unwrap(await api.DELETE("/api/admin/users/{id}/mfa", { params: { path: { id } } })),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ["admin", "users"] }),
  });
}

/** Emails the user a password reset link; the admin never sees or sets the password. */
export function useSendPasswordReset() {
  return useMutation({
    mutationFn: async (id: string) =>
      unwrap(await api.POST("/api/admin/users/{id}/password-reset", { params: { path: { id } } })),
  });
}

export function useAdminRoles() {
  return useQuery({
    queryKey: queryKeys.adminRoles,
    queryFn: async () => unwrap(await api.GET("/api/admin/roles")),
    staleTime: 5 * 60_000,
  });
}

type Role = User["role"];

/** Changes another user's role. They are logged out and get the new permissions at next login. */
export function useChangeUserRole() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async ({ id, role }: { id: string; role: Role }) =>
      unwrap(
        await api.PUT("/api/admin/users/{id}/role", { params: { path: { id } }, body: { role } }),
      ),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ["admin", "users"] }),
  });
}

/** Enables or disables another user. Disabling logs them out everywhere. */
export function useSetUserEnabled() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async ({ id, enabled }: { id: string; enabled: boolean }) =>
      unwrap(
        await api.PUT("/api/admin/users/{id}/enabled", {
          params: { path: { id } },
          body: { enabled },
        }),
      ),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ["admin", "users"] }),
  });
}

/** The product master: every product, sold or not. q matches SKU or name. */
export function useAdminProducts(q: string, page: number) {
  return useQuery({
    queryKey: queryKeys.adminProducts(q, page),
    queryFn: async () =>
      unwrap(
        await api.GET("/api/admin/products", {
          params: { query: { q: q || undefined, page, size: 20 } },
        }),
      ),
    placeholderData: (previous) => previous,
  });
}

/** After a catalog change both the master and the shop's list are stale. */
/** The shop is rendered on the server, so only the admin list is cached here. */
function useInvalidateProducts() {
  const queryClient = useQueryClient();
  return () => queryClient.invalidateQueries({ queryKey: ["admin", "products"] });
}

export function useCreateProduct() {
  const invalidate = useInvalidateProducts();
  return useMutation({
    mutationFn: async (body: ProductInput) => {
      validate(v.zProductRequest, body);
      return unwrap(await api.POST("/api/admin/products", { body }));
    },
    onSuccess: invalidate,
  });
}

/** Send the version that was edited; a 409 means someone else saved first or the SKU is used. */
export function useUpdateProduct() {
  const invalidate = useInvalidateProducts();
  return useMutation({
    mutationFn: async ({ id, ...body }: ProductInput & { id: string; version: number }) => {
      validate(v.zProductUpdateRequest, body);
      return unwrap(await api.PUT("/api/admin/products/{id}", { params: { path: { id } }, body }));
    },
    onSettled: invalidate,
  });
}

/** Downloads every product as CSV; a plain link, so the browser saves the file. */
export const productsCsvUrl = "/api/admin/products/csv";

export type ProductImportResult = components["schemas"]["ProductImportResponse"];

/**
 * Sends a product CSV. With dryRun the server only checks it and says what would change; without,
 * it saves when there is no error (all or nothing). Errors in lines come back in the result, not as
 * a failure; a file that cannot be read at all fails with errors.file.
 */
export function useImportProducts() {
  const invalidate = useInvalidateProducts();
  return useMutation({
    mutationFn: async ({ file, dryRun }: { file: File; dryRun: boolean }) =>
      unwrap(
        await api.POST("/api/admin/products/csv", {
          params: { query: { dryRun } },
          // The generated type says string (binary); the real body is multipart form data.
          body: { file: "" },
          bodySerializer: () => {
            const form = new FormData();
            form.append("file", file);
            return form;
          },
        }),
      ),
    onSuccess: (result) => {
      if (result.applied) {
        return invalidate();
      }
    },
  });
}

export function useCart() {
  return useQuery({
    queryKey: queryKeys.cart,
    queryFn: async () => unwrap(await api.GET("/api/cart")),
  });
}

/**
 * Today's rates from yen, for "about US$…" next to prices. The server asks the rate service about
 * once an hour, so the browser need not ask more often. Empty rates when the service is down.
 */
export function useExchangeRates() {
  return useQuery({
    queryKey: queryKeys.exchangeRates,
    queryFn: async () => unwrap(await api.GET("/api/exchange-rates")),
    staleTime: 60 * 60 * 1000,
  });
}

/**
 * Sets a product's quantity. Optimistic: the cart changes at once and goes back if the server
 * refuses. Pass `product` when it is not in the cart yet, so it can be shown right away.
 */
export function useSetCartQuantity() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async ({ productId, quantity }: CartQuantityChange) =>
      unwrap(
        await api.PUT("/api/cart/items/{productId}", {
          params: { path: { productId } },
          body: { quantity },
        }),
      ),
    onMutate: async ({ productId, quantity, product }) => {
      // A refetch already on its way would overwrite the optimistic cart with an older one.
      await queryClient.cancelQueries({ queryKey: queryKeys.cart });
      const previous = queryClient.getQueryData<Cart>(queryKeys.cart);
      if (previous) {
        queryClient.setQueryData(
          queryKeys.cart,
          withQuantity(previous, productId, quantity, product),
        );
      }
      return { previous };
    },
    onError: (_error, _change, context) => {
      if (context?.previous) queryClient.setQueryData(queryKeys.cart, context.previous);
    },
    // The server's cart is the truth (prices are read there).
    onSuccess: (cart) => queryClient.setQueryData(queryKeys.cart, cart),
  });
}

type CartQuantityChange = { productId: string; quantity: number; product?: CartProduct };

export function useRemoveFromCart() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (productId: string) =>
      unwrap(await api.DELETE("/api/cart/items/{productId}", { params: { path: { productId } } })),
    onSettled: () => queryClient.invalidateQueries({ queryKey: queryKeys.cart }),
  });
}

export function useClearCart() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async () => unwrap(await api.DELETE("/api/cart")),
    onSettled: () => queryClient.invalidateQueries({ queryKey: queryKeys.cart }),
  });
}

/** Emails a password reset link. Succeeds whether or not the address has an account. */
export function useRequestPasswordReset() {
  return useMutation({
    mutationFn: async (email: string) => {
      validate(v.zPasswordResetRequest, { email });
      return unwrap(await api.POST("/api/auth/password-reset", { body: { email } }));
    },
  });
}

/** Sets a new password with the token from the emailed link. The user is logged out everywhere. */
export function useConfirmPasswordReset() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (body: { token: string; newPassword: string }) => {
      validate(v.zPasswordResetConfirmRequest, body);
      return unwrap(await api.POST("/api/auth/password-reset/confirm", { body }));
    },
    onSuccess: () => queryClient.clear(),
  });
}

export function useVerifyEmail() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (token: string) =>
      unwrap(await api.POST("/api/auth/verify-email", { body: { token } })),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: queryKeys.me }),
  });
}

export function useResendVerification() {
  return useMutation({
    mutationFn: async () => unwrap(await api.POST("/api/auth/verify-email/resend")),
  });
}

/** Changes the display name; the header picks it up from the returned user. */
export function useUpdateProfile() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (body: { displayName: string }) => {
      validate(v.zUpdateProfileRequest, body);
      return unwrap(await api.PUT("/api/account/profile", { body }));
    },
    onSuccess: (user) => queryClient.setQueryData(queryKeys.me, user),
  });
}

/** Saves the user's language. The caller then reloads the page in it (i18n/switch-locale.ts). */
export function useUpdateLocale() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (body: { locale: Locale }) => {
      validate(v.zUpdateLocaleRequest, body);
      return unwrap(await api.PUT("/api/account/locale", { body }));
    },
    onSuccess: (user) => queryClient.setQueryData(queryKeys.me, user),
  });
}

/** Changes the password. This device stays logged in; every other one is logged out. */
export function useChangePassword() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (body: { currentPassword: string; newPassword: string }) => {
      validate(v.zChangePasswordRequest, body);
      return unwrap(await api.PUT("/api/account/password", { body }));
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: queryKeys.sessions }),
  });
}

/** Emails a confirmation link to the new address. Nothing changes until it is opened. */
export function useRequestEmailChange() {
  return useMutation({
    mutationFn: async (body: { newEmail: string; currentPassword: string }) => {
      validate(v.zChangeEmailRequest, body);
      return unwrap(await api.POST("/api/account/email", { body }));
    },
  });
}

/** Switches to the new address with the token from the link. Every session ends. */
export function useConfirmEmailChange() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (token: string) =>
      unwrap(await api.POST("/api/account/email/confirm", { body: { token } })),
    onSuccess: () => queryClient.clear(),
  });
}

/** Deletes the account and logs out. */
export function useDeleteAccount() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (body: { currentPassword: string }) => {
      validate(v.zDeleteAccountRequest, body);
      return unwrap(await api.POST("/api/account/delete", { body }));
    },
    onSuccess: () => queryClient.clear(),
  });
}

/** Devices the user is logged in on, most recently active first. */
export function useSessions() {
  return useQuery({
    queryKey: queryKeys.sessions,
    queryFn: async () => unwrap(await api.GET("/api/account/sessions")),
  });
}

/** Logs out one other device. */
export function useEndSession() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (id: string) =>
      unwrap(await api.DELETE("/api/account/sessions/{id}", { params: { path: { id } } })),
    onSettled: () => queryClient.invalidateQueries({ queryKey: queryKeys.sessions }),
  });
}

/** Logs out every device except this one. */
export function useEndOtherSessions() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async () => unwrap(await api.DELETE("/api/account/sessions")),
    onSettled: () => queryClient.invalidateQueries({ queryKey: queryKeys.sessions }),
  });
}

/** Whether two-factor authentication is on, and how many backup codes are left. */
export function useMfaStatus() {
  return useQuery({
    queryKey: queryKeys.mfa,
    queryFn: async () => unwrap(await api.GET("/api/account/mfa")),
  });
}

/** Creates a secret for the authenticator app. Login does not change until it is enabled. */
export function useStartMfaSetup() {
  return useMutation({
    mutationFn: async (body: { currentPassword: string }) => {
      validate(v.zPasswordConfirmRequest, body);
      return unwrap(await api.POST("/api/account/mfa/setup", { body }));
    },
  });
}

/** Turns two-factor authentication on with a code from the app; returns the backup codes. */
export function useEnableMfa() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (body: { code: string }) => {
      validate(v.zMfaEnableRequest, body);
      return unwrap(await api.POST("/api/account/mfa/enable", { body }));
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: queryKeys.mfa }),
  });
}

export function useDisableMfa() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (body: { currentPassword: string }) => {
      validate(v.zPasswordConfirmRequest, body);
      return unwrap(await api.POST("/api/account/mfa/disable", { body }));
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: queryKeys.mfa }),
  });
}

/** Replaces every backup code; the old ones stop working. */
export function useRegenerateBackupCodes() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (body: { currentPassword: string }) => {
      validate(v.zPasswordConfirmRequest, body);
      return unwrap(await api.POST("/api/account/mfa/backup-codes", { body }));
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: queryKeys.mfa }),
  });
}

/** The user's passkeys, most recently used first. */
export function usePasskeys() {
  return useQuery({
    queryKey: queryKeys.passkeys,
    queryFn: async () => unwrap(await api.GET("/api/account/passkeys")),
  });
}

/**
 * Adds a passkey: asks the backend for options (needs the password), lets the browser create
 * the passkey (screen lock prompt), then sends it back to be checked and stored.
 */
export function useAddPasskey() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (body: { currentPassword: string; label: string }) => {
      validate(v.zPasswordConfirmRequest, { currentPassword: body.currentPassword });
      validate(v.zRegisterPasskeyRequest, { credential: {}, label: body.label });
      const options = unwrap(
        await api.POST("/api/account/passkeys/options", {
          body: { currentPassword: body.currentPassword },
        }),
      );
      const credential = await startRegistration({
        optionsJSON: options as unknown as PublicKeyCredentialCreationOptionsJSON,
      });
      return unwrap(
        await api.POST("/api/account/passkeys", {
          body: { credential: { ...credential }, label: body.label },
        }),
      );
    },
    onSettled: () => queryClient.invalidateQueries({ queryKey: queryKeys.passkeys }),
  });
}

export function useDeletePasskey() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (id: string) =>
      unwrap(await api.DELETE("/api/account/passkeys/{id}", { params: { path: { id } } })),
    onSettled: () => queryClient.invalidateQueries({ queryKey: queryKeys.passkeys }),
  });
}

/** Logs in with a passkey the browser offers; no email, password or code. */
export function usePasskeyLogin() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async () => {
      const options = unwrap(await api.POST("/api/auth/passkey/options"));
      const credential = await startAuthentication({
        optionsJSON: options as unknown as PublicKeyCredentialRequestOptionsJSON,
      });
      return unwrap(
        await api.POST("/api/auth/passkey", { body: { credential: { ...credential } } }),
      );
    },
    onSuccess: (user) => queryClient.setQueryData(queryKeys.me, user),
  });
}

/** The social logins that are turned on (Google, GitHub, OpenID Connect); often none. */
export function useSocialProviders() {
  return useQuery({
    queryKey: queryKeys.socialProviders,
    queryFn: async () => unwrap(await api.GET("/api/auth/social")),
    staleTime: 5 * 60_000,
  });
}

/**
 * Where the browser goes to log in with a provider. A page load, not fetch: it leaves for the
 * provider and comes back logged in (or to /login?socialError=...).
 */
export function socialStartUrl(provider: string, next?: string | null) {
  const url = `/api/auth/social/start/${encodeURIComponent(provider)}`;
  return next ? `${url}?next=${encodeURIComponent(next)}` : url;
}

/** After a social login of an account with two-factor authentication: the code. */
export function useSocialCode() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (code: string) => {
      validate(v.zSocialCodeRequest, { code });
      return unwrap(await api.POST("/api/auth/social/code", { body: { code } }));
    },
    onSuccess: (user) => queryClient.setQueryData(queryKeys.me, user),
  });
}

/** The social logins linked to the account. */
export function useSocialLogins() {
  return useQuery({
    queryKey: queryKeys.socialLogins,
    queryFn: async () => unwrap(await api.GET("/api/account/social")),
  });
}

/** Asks to link a provider, then leaves for it; the account page opens again after. */
export function useLinkSocialLogin() {
  return useMutation({
    mutationFn: async (provider: string) =>
      unwrap(await api.POST("/api/account/social/{provider}", { params: { path: { provider } } })),
    onSuccess: ({ url }) => window.location.assign(url),
  });
}

export function useUnlinkSocialLogin() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (provider: string) =>
      unwrap(
        await api.DELETE("/api/account/social/{provider}", { params: { path: { provider } } }),
      ),
    onSettled: () => queryClient.invalidateQueries({ queryKey: queryKeys.socialLogins }),
  });
}

/** Whether the logged-in user agreed to the current terms of service and privacy policy. */
export function useTerms(enabled: boolean) {
  return useQuery({
    queryKey: queryKeys.terms,
    queryFn: async () => unwrap(await api.GET("/api/account/terms")),
    enabled,
  });
}

/** Agrees to `version`; 409 when the terms changed again meanwhile (the status is reloaded). */
export function useAcceptTerms() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (version: string) =>
      unwrap(await api.POST("/api/account/terms", { body: { version } })),
    onSettled: () => queryClient.invalidateQueries({ queryKey: queryKeys.terms }),
  });
}

/** Unread notifications for the bell; checked every minute and when the tab gets focus. */
export function useUnreadCount(enabled: boolean) {
  return useQuery({
    queryKey: queryKeys.unreadCount,
    queryFn: async () => unwrap(await api.GET("/api/notifications/unread-count")).count,
    enabled,
    refetchInterval: 60_000,
  });
}

/** The user's notifications, newest first, one cursor page at a time ("Load more"). */
export function useNotifications() {
  return useInfiniteQuery({
    queryKey: queryKeys.notifications,
    queryFn: async ({ pageParam }) =>
      unwrap(
        await api.GET("/api/notifications", {
          params: { query: { size: 20, ...(pageParam ? { cursor: pageParam } : {}) } },
        }),
      ),
    initialPageParam: "",
    getNextPageParam: (last) => last.nextCursor ?? undefined,
  });
}

export function useMarkNotificationRead() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (id: string) =>
      unwrap(await api.POST("/api/notifications/{id}/read", { params: { path: { id } } })),
    // Also refreshes the bell (its key starts with "notifications").
    onSettled: () => queryClient.invalidateQueries({ queryKey: queryKeys.notifications }),
  });
}

export function useMarkAllNotificationsRead() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async () => unwrap(await api.POST("/api/notifications/read-all")),
    onSettled: () => queryClient.invalidateQueries({ queryKey: queryKeys.notifications }),
  });
}

/** Admin: sends a notice to every user. Resolves to how many got it. */
export function useSendNotice() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (body: { title: string; body: string; link?: string }) => {
      validate(v.zNoticeRequest, body);
      return unwrap(await api.POST("/api/admin/notices", { body })).recipients;
    },
    // The sender is a user too.
    onSuccess: () => queryClient.invalidateQueries({ queryKey: queryKeys.notifications }),
  });
}

/** The server's Web Push key; null when push notifications are not set up on the server. */
export function usePushKey() {
  return useQuery({
    queryKey: queryKeys.pushKey,
    queryFn: async () => unwrap(await api.GET("/api/push/key")).publicKey ?? null,
    staleTime: Infinity,
  });
}

/** Whether this browser can get push notifications, and whether it does for this user. */
export function usePushState(userId: string) {
  return useQuery({
    queryKey: queryKeys.pushState(userId),
    queryFn: async () => {
      if (!pushSupported()) return { supported: false, permission: "denied", on: false } as const;
      const subscription = await currentSubscription();
      return {
        supported: true,
        permission: Notification.permission,
        on: !!subscription && Notification.permission === "granted" && ownedBy(userId),
      } as const;
    },
  });
}

async function savePushSubscription(subscription: PushSubscription) {
  const body = toRequest(subscription);
  validate(v.zPushSubscriptionRequest, body);
  unwrap(await api.PUT("/api/push/subscription", { body }));
}

/** Turns push notifications on in this browser (asks the browser for permission first). */
export function useTurnOnPush() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async ({ serverKey, userId }: { serverKey: string; userId: string }) =>
      savePushSubscription(await subscribe(serverKey, userId)),
    onSettled: () => queryClient.invalidateQueries({ queryKey: queryKeys.push }),
  });
}

/** Turns them off in this browser: at the push service and on the server. */
export function useTurnOffPush() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async () => {
      const endpoint = await unsubscribeBrowser();
      if (endpoint) unwrap(await api.POST("/api/push/unsubscribe", { body: { endpoint } }));
    },
    onSettled: () => queryClient.invalidateQueries({ queryKey: queryKeys.push }),
  });
}

/** Sends a test notification to every browser of the user. Resolves to how many. */
export function useSendTestPush() {
  return useMutation({
    mutationFn: async () => unwrap(await api.POST("/api/push/test")).devices,
  });
}

/**
 * Once per visit: re-saves this browser's subscription (it refreshes the server's copy and ties it
 * to the current login), subscribes again if the server key changed, and drops a subscription that
 * another user turned on here.
 */
export async function syncPushSubscription(userId: string): Promise<void> {
  if (!pushSupported() || Notification.permission !== "granted") return;
  let subscription = await currentSubscription();
  if (!subscription) return;
  if (!ownedBy(userId)) {
    await unsubscribeBrowser();
    return;
  }
  const serverKey = unwrap(await api.GET("/api/push/key")).publicKey;
  if (!serverKey) return;
  if (!madeWithKey(subscription, serverKey)) subscription = await subscribe(serverKey, userId);
  await savePushSubscription(subscription);
}

/**
 * Sign-up open and the announcement, for every page with or without login. Changes reach open
 * pages within a few minutes, or at once on the admin's own.
 */
export function usePublicSettings() {
  return useQuery({
    queryKey: queryKeys.publicSettings,
    queryFn: async () => unwrap(await api.GET("/api/settings/public")),
    staleTime: 60_000,
    refetchInterval: 5 * 60_000,
  });
}

/** Every setting with its value and default (needs SETTINGS_WRITE). */
export function useAdminSettings() {
  return useQuery({
    queryKey: queryKeys.adminSettings,
    queryFn: async () => unwrap(await api.GET("/api/admin/settings")),
  });
}

function useInvalidateSettings() {
  const queryClient = useQueryClient();
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: queryKeys.adminSettings }),
      queryClient.invalidateQueries({ queryKey: queryKeys.publicSettings }),
    ]);
}

/** Send the version that was shown (null at the default); 409 means someone else saved first. */
export function useChangeSetting() {
  const invalidate = useInvalidateSettings();
  return useMutation({
    mutationFn: async ({
      key,
      ...body
    }: {
      key: string;
      value: string;
      version: number | null;
    }) => {
      validate(v.zSettingChangeRequest, body);
      return unwrap(
        await api.PUT("/api/admin/settings/{key}", { params: { path: { key } }, body }),
      );
    },
    onSettled: invalidate,
  });
}

/** Back to the default; 409 when someone else saved first. */
export function useResetSetting() {
  const invalidate = useInvalidateSettings();
  return useMutation({
    mutationFn: async ({ key, version }: { key: string; version: number }) =>
      unwrap(
        await api.DELETE("/api/admin/settings/{key}", {
          params: { path: { key }, query: { version } },
        }),
      ),
    onSettled: invalidate,
  });
}
