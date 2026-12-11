package com.example.app.user;

/**
 * Application roles; the {@code roles} table (V1) has the same names. What each role may do is in
 * {@code role_permissions}, read through {@link RolePermissions}.
 */
public enum Role {
  USER,
  SUPPORT,
  ADMIN;

  public String authority() {
    return "ROLE_" + name();
  }
}
