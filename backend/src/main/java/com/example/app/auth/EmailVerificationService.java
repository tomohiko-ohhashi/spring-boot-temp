package com.example.app.auth;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.common.InvalidLinkException;
import com.example.app.config.SecurityProperties;
import com.example.app.mail.Mailer;
import com.example.app.user.User;
import com.example.app.user.UserMapper;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confirms that a user can read mail sent to their address. Unverified users can still log in; the
 * frontend shows a banner until they confirm. Features that must reach the user by email can check
 * {@code users.email_verified_at} first.
 */
@Service
class EmailVerificationService {

  /** Frontend page that reads the token from the link. */
  static final String LINK_PATH = "/verify-email";

  private final EmailTokens tokens;
  private final UserMapper users;
  private final Mailer mailer;
  private final SecurityProperties properties;
  private final Clock clock;
  private final AuditLog audit;

  EmailVerificationService(
      EmailTokens tokens,
      UserMapper users,
      Mailer mailer,
      SecurityProperties properties,
      Clock clock,
      AuditLog audit) {
    this.tokens = tokens;
    this.users = users;
    this.mailer = mailer;
    this.properties = properties;
    this.clock = clock;
    this.audit = audit;
  }

  /**
   * Emails a confirmation link, unless the address is already confirmed.
   *
   * @return false if a link was sent less than {@code app.security.email-resend-cooldown} ago
   */
  boolean sendLink(User user) {
    if (user.emailVerifiedAt() != null) {
      return true;
    }
    Optional<String> token =
        tokens.issue(
            user.id(),
            EmailTokenPurpose.VERIFY_EMAIL,
            properties.emailVerificationTtl(),
            properties.emailResendCooldown());
    token.ifPresent(t ->
        mailer.send(
            user.email(),
            "Confirm your email address",
            """
            Hello %s,

            Open this link to confirm your email address:

            %s

            The link works once and expires in %s. If you did not create an account, you can \
            ignore this email.
            """
                .formatted(
                    user.displayName(),
                    mailer.link(LINK_PATH, t),
                    Durations.describe(properties.emailVerificationTtl()))));
    return token.isPresent();
  }

  @Transactional
  void confirm(String token) {
    var userId =
        tokens
            .consume(token, EmailTokenPurpose.VERIFY_EMAIL)
            .orElseThrow(InvalidLinkException::new);
    users.markEmailVerified(userId, clock.instant());
    audit
        .event(AuditAction.EMAIL_CONFIRMED)
        .actor(userId, users.findById(userId).map(User::email).orElse(null))
        .target("user", userId)
        .record();
  }
}
