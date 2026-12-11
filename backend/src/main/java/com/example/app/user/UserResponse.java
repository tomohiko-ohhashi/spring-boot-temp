package com.example.app.user;

import java.time.Instant;
import java.util.UUID;

/** Public view of a user. Never exposes the password hash or lock state. */
public record UserResponse(
    UUID id, String email, String displayName, Role role, Instant createdAt) {

  public static UserResponse from(User user) {
    return new UserResponse(
        user.id(), user.email(), user.displayName(), user.role(), user.createdAt());
  }
}
