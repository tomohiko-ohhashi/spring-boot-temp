package com.example.app.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL lives in resources/mapper/EmailTokenMapper.xml. Tokens are passed as SHA-256 hashes. */
@Mapper
interface EmailTokenMapper {

  /**
   * Stores a new token for the user and purpose, replacing the previous one, unless the previous
   * one was created after {@code cooldownStart}.
   *
   * @return 1 if the token was stored, 0 if it was refused because of the cooldown
   */
  int issue(
      @Param("userId") UUID userId,
      @Param("purpose") EmailTokenPurpose purpose,
      @Param("tokenHash") byte[] tokenHash,
      @Param("expiresAt") Instant expiresAt,
      @Param("now") Instant now,
      @Param("cooldownStart") Instant cooldownStart);

  /** Deletes a live token and returns its user, so each token works once. */
  Optional<UUID> consume(
      @Param("tokenHash") byte[] tokenHash,
      @Param("purpose") EmailTokenPurpose purpose,
      @Param("now") Instant now);

  void deleteFor(@Param("userId") UUID userId, @Param("purpose") EmailTokenPurpose purpose);

  void deleteExpired(Instant now);
}
