package com.example.app.common;

/**
 * Every URL the backend serves, in one place. Controllers, {@code SecurityConfig}, Location headers
 * and tests all read them from here, so a path is spelled once.
 *
 * <p>Outside Java: the frontend calls the API through types generated from the OpenAPI document (a
 * wrong path fails the TypeScript build), and the load balancer and WAF rules in infra/terraform
 * match {@link #API} and {@link #AUTH}.
 */
public final class ApiPaths {

  /** Everything under here goes to the backend (the load balancer routes /api/* to it). */
  public static final String API = "/api";

  public static final String AUTH = API + "/auth";
  public static final String AUTH_CSRF = AUTH + "/csrf";
  public static final String AUTH_LOGIN = AUTH + "/login";
  public static final String AUTH_REGISTER = AUTH + "/register";
  public static final String AUTH_LOGOUT = AUTH + "/logout";
  public static final String AUTH_ME = AUTH + "/me";
  public static final String AUTH_VERIFY_EMAIL = AUTH + "/verify-email";
  public static final String AUTH_VERIFY_EMAIL_RESEND = AUTH_VERIFY_EMAIL + "/resend";
  public static final String AUTH_PASSWORD_RESET = AUTH + "/password-reset";
  public static final String AUTH_PASSWORD_RESET_CONFIRM = AUTH_PASSWORD_RESET + "/confirm";
  public static final String AUTH_PASSKEY = AUTH + "/passkey";
  public static final String AUTH_PASSKEY_OPTIONS = AUTH_PASSKEY + "/options";

  /**
   * Social login (Google, GitHub, OpenID Connect). The browser opens {@code START/{provider}}, the
   * provider sends it back to {@code CALLBACK/{provider}}: register that address with the provider.
   */
  public static final String AUTH_SOCIAL = AUTH + "/social";

  public static final String AUTH_SOCIAL_START = AUTH_SOCIAL + "/start";
  public static final String AUTH_SOCIAL_CALLBACK = AUTH_SOCIAL + "/callback";
  public static final String AUTH_SOCIAL_CODE = AUTH_SOCIAL + "/code";

  /** The logged-in user's own account: profile, password, email address, deletion. */
  public static final String ACCOUNT = API + "/account";

  public static final String ACCOUNT_PROFILE = ACCOUNT + "/profile";
  public static final String ACCOUNT_LOCALE = ACCOUNT + "/locale";
  public static final String ACCOUNT_PASSWORD = ACCOUNT + "/password";
  public static final String ACCOUNT_EMAIL = ACCOUNT + "/email";
  public static final String ACCOUNT_EMAIL_CONFIRM = ACCOUNT_EMAIL + "/confirm";
  public static final String ACCOUNT_DELETE = ACCOUNT + "/delete";
  public static final String ACCOUNT_SESSIONS = ACCOUNT + "/sessions";
  public static final String ACCOUNT_SESSION = ACCOUNT_SESSIONS + "/{id}";
  public static final String ACCOUNT_TERMS = ACCOUNT + "/terms";

  /** Two-factor authentication with an authenticator app. */
  public static final String ACCOUNT_MFA = ACCOUNT + "/mfa";

  public static final String ACCOUNT_MFA_SETUP = ACCOUNT_MFA + "/setup";
  public static final String ACCOUNT_MFA_ENABLE = ACCOUNT_MFA + "/enable";
  public static final String ACCOUNT_MFA_DISABLE = ACCOUNT_MFA + "/disable";
  public static final String ACCOUNT_MFA_BACKUP_CODES = ACCOUNT_MFA + "/backup-codes";

  /** Passkeys (WebAuthn). */
  public static final String ACCOUNT_PASSKEYS = ACCOUNT + "/passkeys";

  public static final String ACCOUNT_PASSKEY_OPTIONS = ACCOUNT_PASSKEYS + "/options";
  public static final String ACCOUNT_PASSKEY = ACCOUNT_PASSKEYS + "/{id}";

  /** Social logins linked to the account. */
  public static final String ACCOUNT_SOCIAL = ACCOUNT + "/social";

  public static final String ACCOUNT_SOCIAL_PROVIDER = ACCOUNT_SOCIAL + "/{provider}";

  public static final String NOTES = API + "/notes";

  /** Files attached to a note. */
  public static final String NOTE_ATTACHMENTS = NOTES + "/{noteId}/attachments";

  public static final String NOTE_ATTACHMENT = NOTE_ATTACHMENTS + "/{id}";

  /** The logged-in user's in-app notifications (the bell). */
  public static final String NOTIFICATIONS = API + "/notifications";

  public static final String NOTIFICATIONS_UNREAD_COUNT = NOTIFICATIONS + "/unread-count";
  public static final String NOTIFICATION_READ = NOTIFICATIONS + "/{id}/read";
  public static final String NOTIFICATIONS_READ_ALL = NOTIFICATIONS + "/read-all";

  /** Web Push: notifications on this device while the app is closed. */
  public static final String PUSH = API + "/push";

  public static final String PUSH_KEY = PUSH + "/key";
  public static final String PUSH_SUBSCRIPTION = PUSH + "/subscription";
  public static final String PUSH_UNSUBSCRIBE = PUSH + "/unsubscribe";
  public static final String PUSH_TEST = PUSH + "/test";

  /**
   * The GraphQL study sample (see the graphql package). Also set as spring.graphql.http.path in
   * application.yaml, which cannot read this constant.
   */
  public static final String GRAPHQL = API + "/graphql";

  public static final String PRODUCTS = API + "/products";
  public static final String CART = API + "/cart";

  /** Rates from the shop's currency, from another service (integration.exchangerate). */
  public static final String EXCHANGE_RATES = API + "/exchange-rates";

  /**
   * Webhooks from other systems (integration.webhook). Open to anyone, like the login: each request
   * proves itself with a signature, not a session, and has no CSRF token.
   */
  public static final String WEBHOOKS = API + "/webhooks";

  public static final String WEBHOOK_INVENTORY = WEBHOOKS + "/inventory";

  /** Settings every page needs, before login too (sign-up open, the announcement). */
  public static final String SETTINGS_PUBLIC = API + "/settings/public";

  public static final String ADMIN = API + "/admin";
  public static final String ADMIN_USERS = ADMIN + "/users";
  public static final String ADMIN_USER = ADMIN_USERS + "/{id}";
  public static final String ADMIN_USER_ROLE = ADMIN_USER + "/role";
  public static final String ADMIN_USER_ENABLED = ADMIN_USER + "/enabled";
  public static final String ADMIN_USER_SESSIONS = ADMIN_USER + "/sessions";
  public static final String ADMIN_USER_PASSWORD_RESET = ADMIN_USER + "/password-reset";
  public static final String ADMIN_USER_MFA = ADMIN_USER + "/mfa";
  public static final String ADMIN_ROLES = ADMIN + "/roles";
  public static final String ADMIN_PRODUCTS = ADMIN + "/products";
  public static final String ADMIN_PRODUCT = ADMIN_PRODUCTS + "/{id}";
  public static final String ADMIN_PRODUCTS_CSV = ADMIN_PRODUCTS + "/csv";
  public static final String ADMIN_NOTICES = ADMIN + "/notices";
  public static final String ADMIN_AUDIT_EVENTS = ADMIN + "/audit-events";
  public static final String ADMIN_SETTINGS = ADMIN + "/settings";
  public static final String ADMIN_SETTING = ADMIN_SETTINGS + "/{key}";

  /** Health checks for the load balancer and container platforms. */
  public static final String HEALTH = "/actuator/health";

  public static final String ACTUATOR_INFO = "/actuator/info";

  /** OpenAPI document and Swagger UI (turned off in production). */
  public static final String OPENAPI_DOCS = "/v3/api-docs";

  public static final String SWAGGER_UI = "/swagger-ui";
  public static final String SWAGGER_UI_HTML = "/swagger-ui.html";

  /** Spring Boot's error page, rendered for errors outside controllers. */
  public static final String ERROR = "/error";

  private ApiPaths() {}
}
