package com.example.app.push;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.jspecify.annotations.Nullable;

/** SQL lives in resources/mapper/PushSubscriptionMapper.xml. */
@Mapper
interface PushSubscriptionMapper {

  /**
   * Saves a browser for the user, or refreshes it. An endpoint belongs to one browser, so if
   * another user had it (they logged out and someone else logged in), it moves to this user.
   */
  void upsert(
      @Param("userId") UUID userId,
      @Param("endpoint") String endpoint,
      @Param("p256dh") String p256dh,
      @Param("auth") String auth,
      @Param("vapidPublicKey") String vapidPublicKey,
      @Param("sessionHandle") @Nullable String sessionHandle,
      @Param("userAgent") @Nullable String userAgent);

  /** Returns 0 when it is missing or not the user's. */
  int deleteByEndpoint(@Param("userId") UUID userId, @Param("endpoint") String endpoint);

  void deleteBySessionHandles(@Param("handles") Collection<String> handles);

  void delete(@Param("id") UUID id);

  /** One to send to: made for the current key, and its user is still enabled. */
  @Nullable PushSubscription findSendable(
      @Param("id") UUID id, @Param("vapidPublicKey") String vapidPublicKey);

  /** The user's browsers made for the current key. */
  List<UUID> findIdsByUser(
      @Param("userId") UUID userId, @Param("vapidPublicKey") String vapidPublicKey);

  /** Every enabled user's browsers for the current key, by id, after {@code afterId}. */
  List<UUID> findIdsPage(
      @Param("vapidPublicKey") String vapidPublicKey,
      @Param("afterId") @Nullable UUID afterId,
      @Param("limit") int limit);

  /** Browsers made for another key that have not come back since {@code cutoff}. */
  int deleteOtherKeysSeenBefore(
      @Param("vapidPublicKey") String vapidPublicKey, @Param("cutoff") Instant cutoff);
}
