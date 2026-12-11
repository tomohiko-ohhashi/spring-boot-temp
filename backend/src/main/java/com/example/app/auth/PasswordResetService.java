package com.example.app.auth;

import com.example.app.common.InvalidLinkException;
import com.example.app.config.SecurityProperties;
import com.example.app.mail.Mailer;
import com.example.app.user.User;
import com.example.app.user.UserMapper;
import java.time.Clock;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Forgot password": email a one-time link, then set a new password with it.
 *
 * <p>The request step answers the same way whether or not the address has an account, so it cannot
 * be used to find out who is registered.
 */
@Service
class PasswordResetService {

  /** Frontend page that reads the token from the link. */
  static final String LINK_PATH = "/reset-password";

  private final EmailTokens tokens;
  private final UserMapper users;
  private final Mailer mailer;
  private final PasswordEncoder passwordEncoder;
  private final FindByIndexNameSessionRepository<?> sessions;
  private final LoginThrottle loginThrottle;
  private final SecurityProperties properties;
  private final Clock clock;

  PasswordResetService(
      EmailTokens tokens,
      UserMapper users,
      Mailer mailer,
      PasswordEncoder passwordEncoder,
      FindByIndexNameSessionRepository<?> sessions,
      LoginThrottle loginThrottle,
      SecurityProperties properties,
      Clock clock) {
    this.tokens = tokens;
    this.users = users;
    this.mailer = mailer;
    this.passwordEncoder = passwordEncoder;
    this.sessions = sessions;
    this.loginThrottle = loginThrottle;
    this.properties = properties;
    this.clock = clock;
  }

  /** Emails a reset link if the address belongs to an enabled account. Otherwise does nothing. */
  void requestLink(String email) {
    users
        .findByEmail(email.trim())
        .filter(User::enabled)
        .ifPresent(user ->
            tokens
                .issue(
                    user.id(),
                    EmailTokenPurpose.RESET_PASSWORD,
                    properties.passwordResetTtl(),
                    properties.emailResendCooldown())
                .ifPresent(token ->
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
                                Durations.describe(properties.passwordResetTtl())))));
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
    // Sessions are indexed by the login name, which is the email address.
    sessions.findByPrincipalName(user.email()).keySet().forEach(sessions::deleteById);
  }
}
