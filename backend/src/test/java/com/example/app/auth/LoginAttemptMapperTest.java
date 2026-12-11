package com.example.app.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.TestcontainersConfiguration;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

/** The lockout SQL: counting, locking, clearing and cleanup. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class LoginAttemptMapperTest {

  static final String EMAIL = "mapper@example.com";
  static final String IP = "203.0.113.50";

  @Autowired LoginAttemptMapper attempts;

  final Instant now = Instant.parse("2026-12-01T00:00:00Z");
  final Instant lockUntil = now.plus(Duration.ofMinutes(15));

  @Test
  void locksOnTheThirdFailureWhenTheLimitIsThree() {
    attempts.recordFailure(EMAIL, IP, 3, lockUntil, now);
    attempts.recordFailure(EMAIL, IP, 3, lockUntil, now);
    assertThat(attempts.isLocked(EMAIL, IP, now)).isFalse();

    attempts.recordFailure(EMAIL, IP, 3, lockUntil, now);
    assertThat(attempts.isLocked(EMAIL, IP, now)).isTrue();
    assertThat(attempts.isLocked(EMAIL, "198.51.100.1", now)).isFalse();
    assertThat(attempts.isLocked(EMAIL, IP, lockUntil.plusSeconds(1))).isFalse();
  }

  @Test
  void aLimitOfOneLocksOnTheFirstFailure() {
    attempts.recordFailure(EMAIL, IP, 1, lockUntil, now);
    assertThat(attempts.isLocked(EMAIL, IP, now)).isTrue();
  }

  @Test
  void clearForgetsEarlierFailures() {
    attempts.recordFailure(EMAIL, IP, 2, lockUntil, now);
    attempts.clear(EMAIL, IP);
    attempts.recordFailure(EMAIL, IP, 2, lockUntil, now);
    assertThat(attempts.isLocked(EMAIL, IP, now)).isFalse();
  }

  @Test
  void cleanupKeepsActiveLocks() {
    attempts.recordFailure("old@example.com", IP, 5, lockUntil, now);
    attempts.recordFailure(EMAIL, IP, 1, lockUntil, now);

    int deleted = attempts.deleteOlderThan(now.plus(Duration.ofMinutes(5)));

    assertThat(deleted).isEqualTo(1);
    assertThat(attempts.isLocked(EMAIL, IP, now)).isTrue();
  }
}
