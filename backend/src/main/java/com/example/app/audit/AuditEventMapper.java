package com.example.app.audit;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.jspecify.annotations.Nullable;

/** SQL lives in resources/mapper/AuditEventMapper.xml. Rows are only ever added or expired. */
@Mapper
interface AuditEventMapper {

  void insert(
      @Param("action") AuditAction action,
      @Param("actorId") @Nullable UUID actorId,
      @Param("actorEmail") @Nullable String actorEmail,
      @Param("targetType") @Nullable String targetType,
      @Param("targetId") @Nullable String targetId,
      @Param("clientIp") @Nullable String clientIp,
      @Param("userAgent") @Nullable String userAgent,
      @Param("details") String details);

  /**
   * Newest first, after the given row when continuing. {@code userId} matches events by or about
   * that user; {@code emailPrefix} (escaped for LIKE) matches the start of the actor's email (also
   * failed logins, which have no user).
   */
  List<AuditEvent> findPage(
      @Param("filter") AuditFilter filter,
      @Param("emailPrefix") @Nullable String emailPrefix,
      @Param("afterOccurredAt") @Nullable Instant afterOccurredAt,
      @Param("afterId") @Nullable UUID afterId,
      @Param("limit") int limit);

  int deleteOlderThan(@Param("before") Instant before);
}
