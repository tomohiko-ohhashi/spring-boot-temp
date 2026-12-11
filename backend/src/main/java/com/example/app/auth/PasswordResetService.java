package com.example.app.auth;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.common.InvalidLinkException;
import com.example.app.config.SecurityProperties;
import com.example.app.mail.Mailer;
import com.example.app.user.User;
import com.example.app.user.UserMapper;
import java.time.Clock;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Forgot password": email a one-time link, then set a new password with it.
 *
 * <p>The request step answers the same way whether or not the address has an account, so it cannot
 * be used to find out who is registered.
 */
@Service
public class PasswordResetService {

  /** Frontend page that reads the token from the link. */
  static final String LINK_PATH = "/reset-password";

  private final EmailTokens tokens;
  private final UserMapper users;
  private final Mailer mailer;
  private final PasswordEncoder passwordEncoder;
  private final DeviceSessions deviceSessions;
  private final LoginThrottle loginThrottle;
  private final SecurityProperties properties;
  private final Clock clock;
  private final AuditLog audit;

  PasswordResetService(
      EmailTokens tokens,
      UserMapper users,
      Mailer mailer,
      PasswordEncoder passwordEncoder,
      DeviceSessions deviceSessions,
      LoginThrottle loginThrottle,
      SecurityProperties properties,
      Clock clock,
      AuditLog audit) {
    this.tokens = tokens;
    this.users = users;
    this.mailer = mailer;
    this.passwordEncoder = passwordEncoder;
    this.deviceSessions = deviceSessions;
    this.loginThrottle = loginThrottle;
    this.properties = properties;
    this.clock = clock;
    this.audit = audit;
  }

  /** Emails a reset link if the address belongs to an enabled account. Otherwise does nothing. */
  void requestLink(String email) {
    users.findByEmail(email.trim()).filter(User::enabled).ifPresent(this::sendLink);
  }

  /**
   * Emails the user a reset link, also when an admin asks for it on their behalf. The admin never
   * sees or chooses the password.
   *
   * @return false when a link was sent too recently (the cooldown), so nothing was sent
   */
  public boolean sendLink(User user) {
    return tokens
        .issue(
            user.id(),
            EmailTokenPurpose.RESET_PASSWORD,
            properties.passwordResetTtl(),
            properties.emailResendCooldown())
        .map(token -> {
          mailer.send(
              user.email(),
              "Reset your password",
              """
              Hello %s,

              Open this link to choose a new password:

              %s

              The link works once and expires in %s. If you did not ask for this, you \
              can ignore this email: your password stays the same.
              """
                  .formatted(
                      user.displayName(),
                      mailer.link(LINK_PATH, token),
                      Durations.describe(properties.passwordResetTtl())));
          return true;
        })
        .orElse(false);
  }

  /**
   * Sets the new password and logs the user out everywhere, so whoever knew the old password loses
   * access.
   */
  @Transactional
  void reset(String token, String newPassword) {
    UUID userId =
        tokens
            .consume(token, EmailTokenPurpose.RESET_PASSWORD)
            .orElseThrow(InvalidLinkException::new);
    User user = users.findById(userId).orElseThrow(InvalidLinkException::new);
    users.updatePassword(userId, passwordEncoder.encode(newPassword), clock.instant());
    // The new password also proves the address works; an old confirmation link is not needed.
    tokens.revokeEmailVerification(userId);
    loginThrottle.clearEmail(user.email());
    deviceSessions.endAllExcept(user.email(), null);
    audit
        .event(AuditAction.PASSWORD_RESET)
        .actor(user.id(), user.email())
        .target("user", user.id())
        .record();
  }
}
