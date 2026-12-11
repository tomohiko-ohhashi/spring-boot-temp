package com.example.app.notification;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A row of {@code notifications}. */
record Notification(
    UUID id,
    UUID userId,
    String title,
    String body,
    @Nullable String link,
    Instant createdAt,
    @Nullable Instant readAt) {}
