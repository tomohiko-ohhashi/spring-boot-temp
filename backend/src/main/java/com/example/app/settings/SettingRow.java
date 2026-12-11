package com.example.app.settings;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A row of {@code app_settings}: a value that differs from the default.
 *
 * @param updatedByEmail the email of {@code updatedBy}; null once that user is deleted
 */
public record SettingRow(
    String key,
    String value,
    long version,
    Instant updatedAt,
    @Nullable UUID updatedBy,
    @Nullable String updatedByEmail) {}
