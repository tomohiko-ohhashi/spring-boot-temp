package com.example.app.auth;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A row of {@code user_identities}: a social login linked to a user (V18). */
record UserIdentity(
    String provider,
    String subject,
    UUID userId,
    @Nullable String email,
    Instant createdAt,
    Instant lastUsedAt) {}
