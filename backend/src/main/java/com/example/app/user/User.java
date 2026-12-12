package com.example.app.user;

import com.example.app.common.Languages;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A row of the {@code users} table (see V1__create_users.sql).
 *
 * @param passwordHash null for an account made with a social login that never set a password
 * @param locale the user's language, one of {@link Languages#SUPPORTED}
 */
public record User(
    UUID id,
    String email,
    String displayName,
    @Nullable String passwordHash,
    Role role,
    boolean enabled,
    String locale,
    @Nullable Instant emailVerifiedAt,
    @Nullable Instant lastLoginAt,
    Instant createdAt,
    Instant updatedAt,
    long version) {}
