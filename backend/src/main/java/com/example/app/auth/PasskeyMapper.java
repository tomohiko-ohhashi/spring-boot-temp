package com.example.app.auth;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.jspecify.annotations.Nullable;

/** SQL lives in resources/mapper/PasskeyMapper.xml. */
@Mapper
interface PasskeyMapper {

  Optional<PasskeyUser> findUserByHandle(byte[] userHandle);

  /** The user and their handle; the handle is null when they have no passkey yet. */
  Optional<PasskeyUser> findUserByEmail(String email);

  void insertUser(@Param("userId") UUID userId, @Param("userHandle") byte[] userHandle);

  void deleteUserByHandle(byte[] userHandle);

  Optional<Passkey> findById(byte[] credentialId);

  List<Passkey> findByUserHandle(byte[] userHandle);

  /** The user's passkeys, most recently used first. */
  List<Passkey> findByUserId(UUID userId);

  /** Stores a new passkey, or the new counter and last use of an existing one. */
  void save(Passkey passkey);

  void deleteById(byte[] credentialId);

  /**
   * @return 1, or 0 when the user has no such passkey
   */
  int delete(@Param("userId") UUID userId, @Param("credentialId") byte[] credentialId);

  /**
   * @param userHandle null when the user has not registered a passkey yet
   */
  record PasskeyUser(UUID userId, byte @Nullable [] userHandle, String email, String displayName) {}

  record Passkey(
      byte[] credentialId,
      byte[] userHandle,
      byte[] publicKey,
      long signatureCount,
      boolean uvInitialized,
      boolean backupEligible,
      boolean backupState,
      String transports,
      @Nullable String credentialType,
      byte @Nullable [] attestationObject,
      byte @Nullable [] attestationClientDataJson,
      String label,
      Instant createdAt,
      Instant lastUsedAt) {}
}
