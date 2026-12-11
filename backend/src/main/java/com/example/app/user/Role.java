package com.example.app.user;

/** Application roles. Stored as text; the CHECK constraint in V1 lists the allowed values. */
public enum Role {
  USER,
  ADMIN;

  public String authority() {
    return "ROLE_" + name();
  }
}
