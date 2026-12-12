package com.example.app.audit;

import com.example.app.common.LikePatterns;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Narrows the audit log ({@code ?action=LOGIN_FAILED&email=bob&from=...}). Every field is optional.
 *
 * @param action only this kind of event
 * @param user events done by this user or done to them
 * @param email actor emails starting with this (finds failed logins for unknown addresses too)
 * @param from on or after
 * @param to before
 */
public record AuditFilter(
    @Nullable AuditAction action,
    @Nullable UUID user,
    @Size(max = 254) @Nullable String email,
    @Schema(format = "date-time") @Nullable Instant from,
    @Schema(format = "date-time") @Nullable Instant to) {

  /** The email filter escaped for LIKE and lower-cased (emails are stored that way); or null. */
  public @Nullable String emailPrefix() {
    String text = LikePatterns.contains(email);
    return text == null ? null : text.toLowerCase(Locale.ROOT);
  }
}
