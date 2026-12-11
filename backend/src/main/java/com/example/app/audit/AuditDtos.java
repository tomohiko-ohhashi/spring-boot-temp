package com.example.app.audit;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Request and response bodies of the audit log API. */
public final class AuditDtos {

  private AuditDtos() {}

  /**
   * One event.
   *
   * @param actorId who did it; null for someone not logged in (a failed login)
   * @param actorEmail their email at the time, or the email typed in a failed login
   * @param targetType what it was done to ({@code user}, {@code product}, ...)
   * @param details facts such as a role before and after
   */
  public record AuditEventResponse(
      UUID id,
      Instant occurredAt,
      AuditAction action,
      @Schema(
              types = {"string", "null"},
              format = "uuid")
          @Nullable UUID actorId,
      @Schema(types = {"string", "null"}) @Nullable String actorEmail,
      @Schema(types = {"string", "null"}) @Nullable String targetType,
      @Schema(types = {"string", "null"}) @Nullable String targetId,
      @Schema(types = {"string", "null"}) @Nullable String clientIp,
      @Schema(types = {"string", "null"}) @Nullable String userAgent,
      Map<String, Object> details) {}
}
