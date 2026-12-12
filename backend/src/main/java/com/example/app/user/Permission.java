package com.example.app.user;

/**
 * Things a role may be allowed to do. Code checks permissions, never role names, so a new role is
 * only rows in {@code roles} and {@code role_permissions}. The constant names are stored in {@code
 * role_permissions.permission} and used as Spring Security authorities.
 *
 * <p>Add a constant here, grant it in a migration, and protect the endpoint with
 * {@code @RequirePermission}.
 */
public enum Permission {
  /** See the user list. */
  USER_READ,
  /** Change a user's role and enable or disable them. */
  USER_WRITE,
  /** Maintain the product catalog: see every product, add, edit, stop selling. */
  PRODUCT_WRITE,
  /** Send a notice to every user (it appears under their bell). */
  NOTICE_SEND,
  /** Read the audit log: who did what, when and from which IP address. */
  AUDIT_READ,
  /** Change the settings on the settings screen (sign-up open, announcement, limits). */
  SETTINGS_WRITE
}
