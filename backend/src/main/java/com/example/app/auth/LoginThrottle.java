package com.example.app.auth;

import com.example.app.config.SecurityProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Locks out password guessing per (email, client IP) after {@code app.security.max-failed-logins}
 * failures, for {@code app.security.lock-duration}.
 *
 * <p>Locking the pair instead of the whole account means a stranger cannot lock the real owner out.
 * Guessing from many addresses is left to the rate limits in front of the app (the WAF rules in
 * infra/terraform). The client IP is the one Tomcat resolves from X-Forwarded-For, trusting only
 * private-network proxies ({@code server.forward-headers-strategy: native}).
 */
@Service
class LoginThrottle {

  private final LoginAttemptMapper attempts;
  private final SecurityProperties properties;
  private final Clock clock;

  LoginThrottle(LoginAttemptMapper attempts, SecurityProperties properties, Clock clock) {
    this.attempts = attempts;
    this.properties = properties;
    this.clock = clock;
  }

  boolean isLocked(String email, String clientIp) {
    return attempts.isLocked(normalize(email), clientIp, clock.instant());
  }

  /**
   * Counts a wrong password. Runs in its own transaction, so the failure sticks even when the
   * caller's transaction rolls back because of it (a wrong current password on the account page).
   */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  void recordFailure(String email, String clientIp) {
    Instant now = clock.instant();
    attempts.recordFailure(
        normalize(email),
        clientIp,
        properties.maxFailedLogins(),
        now.plus(properties.lockDuration()),
        now);
  }

  void recordSuccess(String email, String clientIp) {
    attempts.clear(normalize(email), clientIp);
  }

  /** Lifts every lock on this email, after its owner proved control of it (password reset). */
  void clearEmail(String email) {
    attempts.clearEmail(normalize(email));
  }

  /** Forgets failures (and expired locks) older than a day. */
  @Scheduled(cron = "0 17 * * * *")
  @SchedulerLock(name = "login-attempt-cleanup")
  void deleteOldAttempts() {
    attempts.deleteOlderThan(clock.instant().minus(Duration.ofDays(1)));
  }

  private static String normalize(String email) {
    return email.trim().toLowerCase(Locale.ROOT);
  }
}
