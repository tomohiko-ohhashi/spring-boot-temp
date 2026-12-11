package com.example.app.user;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL lives in resources/mapper/UserMapper.xml. */
@Mapper
public interface UserMapper {

  Optional<User> findById(UUID id);

  /** Emails are compared case-insensitively (unique index on lower(email)). */
  Optional<User> findByEmail(String email);

  boolean existsByEmail(String email);

  /** Inserts and returns the stored row (id, timestamps and defaults filled in by PostgreSQL). */
  User insert(
      @Param("email") String email,
      @Param("displayName") String displayName,
      @Param("passwordHash") String passwordHash,
      @Param("role") Role role);

  /** Sets {@code email_verified_at} unless it is already set. */
  void markEmailVerified(@Param("id") UUID id, @Param("now") Instant now);

  /**
   * Replaces the password hash. Also marks the email verified: the reset link proved the user can
   * read it.
   */
  void updatePassword(
      @Param("id") UUID id, @Param("passwordHash") String passwordHash, @Param("now") Instant now);

  /** Sets the display name and returns the updated row (empty if the user is gone). */
  Optional<User> updateDisplayName(
      @Param("id") UUID id, @Param("displayName") String displayName, @Param("now") Instant now);

  /** Replaces the password hash of a logged-in user (no email proof involved). */
  void changePassword(
      @Param("id") UUID id, @Param("passwordHash") String passwordHash, @Param("now") Instant now);

  /** Switches to an address the user just confirmed through a link sent to it. */
  void changeEmail(@Param("id") UUID id, @Param("email") String email, @Param("now") Instant now);

  /** Deletes the user; notes and email tokens go with it ({@code ON DELETE CASCADE}). */
  void delete(UUID id);

  long countByRole(Role role);

  List<User> findPage(@Param("limit") int limit, @Param("offset") long offset);

  long count();
}
