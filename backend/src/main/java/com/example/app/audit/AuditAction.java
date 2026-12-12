package com.example.app.audit;

/**
 * What happened. The constant names are stored in {@code audit_events.action}, so rename one only
 * together with a migration that renames the stored rows.
 */
public enum AuditAction {
  // Sign-in
  LOGIN,
  LOGIN_FAILED,
  LOGOUT,
  // The user's own account
  ACCOUNT_CREATED,
  EMAIL_CONFIRMED,
  PASSWORD_CHANGED,
  PASSWORD_RESET,
  EMAIL_CHANGED,
  ACCOUNT_DELETED,
  MFA_ENABLED,
  MFA_DISABLED,
  BACKUP_CODES_REPLACED,
  PASSKEY_ADDED,
  PASSKEY_REMOVED,
  SOCIAL_LOGIN_LINKED,
  SOCIAL_LOGIN_UNLINKED,
  SESSION_ENDED,
  OTHER_SESSIONS_ENDED,
  // Admins acting on users
  USER_ROLE_CHANGED,
  USER_ENABLED,
  USER_DISABLED,
  USER_SESSIONS_ENDED,
  USER_MFA_RESET,
  USER_PASSWORD_RESET_SENT,
  // Admins acting on everyone
  PRODUCT_CREATED,
  PRODUCT_UPDATED,
  PRODUCTS_EXPORTED,
  PRODUCTS_IMPORTED,
  NOTICE_SENT,
  SETTING_CHANGED,
  SETTING_RESET
}
