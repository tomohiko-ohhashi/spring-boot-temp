package com.example.app.auth;

import java.time.Instant;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL lives in resources/mapper/LoginAttemptMapper.xml. Emails are passed lower-cased. */
@Mapper
interface LoginAttemptMapper {

  boolean isLocked(
      @Param("email") String email, @Param("clientIp") String clientIp, @Param("now") Instant now);

  void recordFailure(
      @Param("email") String email,
      @Param("clientIp") String clientIp,
      @Param("maxAttempts") int maxAttempts,
      @Param("lockUntil") Instant lockUntil,
      @Param("now") Instant now);

  void clear(@Param("email") String email, @Param("clientIp") String clientIp);

  /** Forgets failures and locks for this email from every client IP. */
  void clearEmail(String email);

  int deleteOlderThan(Instant cutoff);
}
