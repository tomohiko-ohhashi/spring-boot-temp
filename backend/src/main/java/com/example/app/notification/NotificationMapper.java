package com.example.app.notification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.jspecify.annotations.Nullable;

/**
 * SQL lives in resources/mapper/NotificationMapper.xml. Every statement that reads or changes one
 * user's rows is scoped by {@code userId}.
 */
@Mapper
interface NotificationMapper {

  /** Newest first; with {@code afterCreatedAt}/{@code afterId} it continues after that row. */
  List<Notification> findPage(
      @Param("userId") UUID userId,
      @Param("afterCreatedAt") @Nullable Instant afterCreatedAt,
      @Param("afterId") @Nullable UUID afterId,
      @Param("limit") int limit);

  long countUnread(@Param("userId") UUID userId);

  void insert(
      @Param("userId") UUID userId,
      @Param("title") String title,
      @Param("body") String body,
      @Param("link") @Nullable String link);

  /** One row for every enabled user; returns how many. */
  int insertForAllUsers(
      @Param("title") String title,
      @Param("body") String body,
      @Param("link") @Nullable String link);

  /** Marks it read (keeping the first time); 0 when it is missing or not the user's. */
  int markRead(@Param("id") UUID id, @Param("userId") UUID userId, @Param("now") Instant now);

  void markAllRead(@Param("userId") UUID userId, @Param("now") Instant now);

  /** Every user's notifications read before {@code cutoff}; returns how many. */
  int deleteReadBefore(@Param("cutoff") Instant cutoff);
}
