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

  List<User> findPage(@Param("limit") int limit, @Param("offset") long offset);

  long count();

  /**
   * Counts a failed login in one atomic statement (safe under concurrent attempts) and locks the
   * account once {@code maxAttempts} is reached.
   */
  int recordFailedLogin(
      @Param("email") String email,
      @Param("maxAttempts") int maxAttempts,
      @Param("lockUntil") Instant lockUntil);

  int resetFailedLogins(UUID id);
}
