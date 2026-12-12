package com.example.app.user;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Public view of a user. Never exposes the password hash or lock state.
 *
 * @param hasPassword false for an account made with a social login that never set a password
 * @param emailVerified whether the user opened the confirmation link sent to {@code email}
 * @param enabled false when an admin disabled the account
 * @param locale the language the user chose for the app and for emails
 * @param lastLoginAt the last successful login, if any
 * @param permissions what the user's role may do; the frontend hides what is not allowed (the
 *     backend still checks every call)
 */
public record UserResponse(
    UUID id,
    String email,
    String displayName,
    Role role,
    List<Permission> permissions,
    boolean hasPassword,
    boolean emailVerified,
    boolean enabled,
    @Schema(allowableValues = {"en", "ja"}) String locale,
    @Nullable Instant lastLoginAt,
    Instant createdAt) {

  public static UserResponse from(User user, Set<Permission> permissions) {
    return new UserResponse(
        user.id(),
        user.email(),
        user.displayName(),
        user.role(),
        permissions.stream().sorted().toList(),
        user.passwordHash() != null,
        user.emailVerifiedAt() != null,
        user.enabled(),
        user.locale(),
        user.lastLoginAt(),
        user.createdAt());
  }
}
