package com.example.app.auth;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.jspecify.annotations.Nullable;

/** SQL lives in resources/mapper/MfaMapper.xml. Backup codes are passed as SHA-256 hashes. */
@Mapper
interface MfaMapper {

  Optional<StoredSecret> find(UUID userId);

  boolean isEnabled(UUID userId);

  /**
   * Stores a new secret for a setup that is not finished yet, replacing an earlier unfinished one.
   *
   * @return 1, or 0 when two-factor authentication is already on (the secret is left alone)
   */
  int savePending(
      @Param("userId") UUID userId, @Param("secret") byte[] secret, @Param("now") Instant now);

  /**
   * Turns on a pending setup.
   *
   * @return 1, or 0 when there is no pending setup
   */
  int enable(@Param("userId") UUID userId, @Param("step") long step, @Param("now") Instant now);

  /**
   * Records that a code for {@code step} was used. Refuses a step that is not newer than the last
   * one, so the same code cannot log in twice.
   *
   * @return 1, or 0 when the step was already used
   */
  int useStep(@Param("userId") UUID userId, @Param("step") long step);

  /** Deletes the secret, finished or not, and the backup codes. */
  void delete(UUID userId);

  void deleteBackupCodes(UUID userId);

  void insertBackupCodes(@Param("userId") UUID userId, @Param("hashes") List<byte[]> hashes);

  /**
   * Marks an unused backup code used.
   *
   * @return 1, or 0 when the code is unknown or used
   */
  int useBackupCode(
      @Param("userId") UUID userId, @Param("hash") byte[] hash, @Param("now") Instant now);

  int countUnusedBackupCodes(UUID userId);

  /**
   * @param secret encrypted, see {@link MfaSecretCipher}
   * @param enabledAt null while the setup is not finished
   */
  record StoredSecret(byte[] secret, @Nullable Instant enabledAt) {}
}
