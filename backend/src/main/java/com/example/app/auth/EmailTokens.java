package com.example.app.auth;

import com.example.app.auth.EmailTokenMapper.ConsumedToken;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.jspecify.annotations.Nullable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * One-time tokens for links sent by email. A token is 256 random bits (43 URL-safe characters);
 * only its SHA-256 hash is stored, and using it deletes it.
 */
@Service
class EmailTokens {

  private static final SecureRandom RANDOM = new SecureRandom();

  private final EmailTokenMapper tokens;
  private final Clock clock;

  EmailTokens(EmailTokenMapper tokens, Clock clock) {
    this.tokens = tokens;
    this.clock = clock;
  }

  /**
   * Creates a token, replacing the user's previous one for this purpose.
   *
   * @return the token to put in the link, or empty if the previous one is younger than {@code
   *     cooldown}
   */
  Optional<String> issue(UUID userId, EmailTokenPurpose purpose, Duration ttl, Duration cooldown) {
    return store(userId, purpose, null, ttl, cooldown);
  }

  /** Like {@link #issue}, for a link that confirms {@code newEmail} as the user's new address. */
  Optional<String> issueEmailChange(UUID userId, String newEmail, Duration ttl, Duration cooldown) {
    return store(userId, EmailTokenPurpose.CHANGE_EMAIL, newEmail, ttl, cooldown);
  }

  private Optional<String> store(
      UUID userId,
      EmailTokenPurpose purpose,
      @Nullable String newEmail,
      Duration ttl,
      Duration cooldown) {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    Instant now = clock.instant();
    int stored =
        tokens.issue(
            userId, purpose, hash(token), newEmail, now.plus(ttl), now, now.minus(cooldown));
    return stored == 1 ? Optional.of(token) : Optional.empty();
  }

  /** Uses up a token. Empty if it is unknown, already used, expired or for another purpose. */
  Optional<UUID> consume(String token, EmailTokenPurpose purpose) {
    return tokens.consume(hash(token), purpose, clock.instant()).map(ConsumedToken::userId);
  }

  /** Uses up an email change token and returns the user and the new address. */
  Optional<ConsumedToken> consumeEmailChange(String token) {
    return tokens.consume(hash(token), EmailTokenPurpose.CHANGE_EMAIL, clock.instant());
  }

  /** Cancels the user's pending email confirmation link, if any. */
  void revokeEmailVerification(UUID userId) {
    tokens.deleteFor(userId, EmailTokenPurpose.VERIFY_EMAIL);
  }

  /** Expired tokens are never used again; drop them once an hour. */
  @Scheduled(cron = "0 23 * * * *")
  @SchedulerLock(name = "email-token-cleanup")
  void deleteExpired() {
    tokens.deleteExpired(clock.instant());
  }

  private static byte[] hash(String token) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is always available", e);
    }
  }
}
