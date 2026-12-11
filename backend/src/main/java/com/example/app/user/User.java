package com.example.app.user;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A row of the {@code users} table (see V1__create_users.sql). */
public record User(
    UUID id,
    String email,
    String displayName,
    String passwordHash,
    Role role,
    boolean enabled,
    @Nullable Instant emailVerifiedAt,
    @Nullable Instant lastLoginAt,
    Instant createdAt,
    Instant updatedAt,
    long version) {}
