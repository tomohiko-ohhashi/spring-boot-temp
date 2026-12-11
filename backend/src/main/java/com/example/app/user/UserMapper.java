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

  List<User> findPage(@Param("limit") int limit, @Param("offset") long offset);

  long count();
}
