package com.example.app.audit;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A row of {@code audit_events}; {@code details} is the JSON text. */
record AuditEvent(
    UUID id,
    Instant occurredAt,
    AuditAction action,
    @Nullable UUID actorId,
    @Nullable String actorEmail,
    @Nullable String targetType,
    @Nullable String targetId,
    @Nullable String clientIp,
    @Nullable String userAgent,
    String details) {}
