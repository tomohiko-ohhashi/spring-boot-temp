package com.example.app.user;

import java.time.Instant;
import java.util.UUID;

/**
 * Public view of a user. Never exposes the password hash or lock state.
 *
 * @param emailVerified whether the user opened the confirmation link sent to {@code email}
 */
public record UserResponse(
    UUID id,
    String email,
    String displayName,
    Role role,
    boolean emailVerified,
    Instant createdAt) {

  public static UserResponse from(User user) {
    return new UserResponse(
        user.id(),
        user.email(),
        user.displayName(),
        user.role(),
        user.emailVerifiedAt() != null,
        user.createdAt());
  }
}
