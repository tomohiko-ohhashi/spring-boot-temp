package com.example.app.auth;

import com.example.app.auth.EmailTokenMapper.ConsumedToken;
import com.example.app.common.ConflictException;
import com.example.app.common.InvalidFieldException;
import com.example.app.common.InvalidLinkException;
import com.example.app.common.NotFoundException;
import com.example.app.common.TooManyRequestsException;
import com.example.app.config.SecurityProperties;
import com.example.app.mail.Mailer;
import com.example.app.user.Role;
import com.example.app.user.User;
import com.example.app.user.UserDeletedEvent;
import com.example.app.user.UserMapper;
import java.time.Clock;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What a logged-in user can change about their own account.
 *
 * <p>Every sensitive change asks for the current password, so a session left open on a shared
 * computer is not enough to take the account over. Wrong guesses count towards the same lockout as
 * failed logins.
 */
@Service
class AccountService {

  /** Frontend page that reads the token from the email change link. */
  static final String EMAIL_CHANGE_LINK_PATH = "/confirm-email-change";

  /** Frontend page where a user asks for a password reset link. */
  private static final String FORGOT_PASSWORD_PATH = "/forgot-password";

  private static final String CURRENT_PASSWORD = "currentPassword";

  private final UserMapper users;
  private final EmailTokens tokens;
  private final Mailer mailer;
  private final PasswordEncoder passwordEncoder;
  private final LoginThrottle loginThrottle;
  private final FindByIndexNameSessionRepository<?> sessions;
  private final ApplicationEventPublisher events;
  private final SecurityProperties properties;
  private final Clock clock;

  AccountService(
      UserMapper users,
      EmailTokens tokens,
      Mailer mailer,
      PasswordEncoder passwordEncoder,
      LoginThrottle loginThrottle,
      FindByIndexNameSessionRepository<?> sessions,
      ApplicationEventPublisher events,
      SecurityProperties properties,
      Clock clock) {
    this.users = users;
    this.tokens = tokens;
    this.mailer = mailer;
    this.passwordEncoder = passwordEncoder;
    this.loginThrottle = loginThrottle;
    this.sessions = sessions;
    this.events = events;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional
  User updateProfile(UUID userId, AccountDtos.UpdateProfileRequest request) {
    return users
        .updateDisplayName(userId, request.displayName().trim(), clock.instant())
        .orElseThrow(() -> new NotFoundException("Account not found."));
  }

  /**
   * Sets a new password and logs out every other session; the one making the change stays.
   *
   * @param currentSessionId the session to keep, or null to log out everywhere
   */
  @Transactional
  void changePassword(
      UUID userId,
      AccountDtos.ChangePasswordRequest request,
      String clientIp,
      @Nullable String currentSessionId) {
    User user = checkPassword(userId, request.currentPassword(), clientIp);
    users.changePassword(userId, passwordEncoder.encode(request.newPassword()), clock.instant());
    endSessions(user.email(), currentSessionId);
    mailer.send(
        user.email(),
        "Your password was changed",
        """
        Hello %s,

        The password of your account was just changed, and every other device was logged out.

        If this was not you, reset your password right away: %s
        """
            .formatted(user.displayName(), mailer.page(FORGOT_PASSWORD_PATH)));
  }

  /**
   * Sends a confirmation link to the new address. Nothing changes until it is opened, so a typo
   * cannot lock the user out.
   */
  @Transactional
  void requestEmailChange(UUID userId, AccountDtos.ChangeEmailRequest request, String clientIp) {
    User user = checkPassword(userId, request.currentPassword(), clientIp);
    String newEmail = normalize(request.newEmail());
    if (newEmail.equals(user.email())) {
      throw new InvalidFieldException("newEmail", "This is already your email address.");
    }
    if (users.existsByEmail(newEmail)) {
      throw alreadyRegistered();
    }
    String token =
        tokens
            .issueEmailChange(
                userId,
                newEmail,
                properties.emailVerificationTtl(),
                properties.emailResendCooldown())
            .orElseThrow(() ->
                new TooManyRequestsException("A link was just sent. Wait a minute and try again."));
    mailer.send(
        newEmail,
        "Confirm your new email address",
        """
        Hello %s,

        Open this link to use this address for your account from now on:

        %s

        The link works once and expires in %s. Until then, you keep logging in with %s. If you \
        did not ask for this, you can ignore this email.
        """
            .formatted(
                user.displayName(),
                mailer.link(EMAIL_CHANGE_LINK_PATH, token),
                Durations.describe(properties.emailVerificationTtl()),
                user.email()));
  }

  /**
   * Switches to the confirmed address, tells the old one, and logs out everywhere: sessions are
   * indexed by the login name, so they would no longer be found by a later password reset.
   */
  @Transactional
  void confirmEmailChange(String token) {
    ConsumedToken consumed =
        tokens.consumeEmailChange(token).orElseThrow(InvalidLinkException::new);
    String newEmail = Objects.requireNonNull(consumed.newEmail(), "CHANGE_EMAIL without address");
    User user = users.findById(consumed.userId()).orElseThrow(InvalidLinkException::new);
    try {
      users.changeEmail(user.id(), newEmail, clock.instant());
    } catch (DuplicateKeyException e) {
      // Someone registered the address after the link was sent.
      throw alreadyRegistered();
    }
    endSessions(user.email(), null);
    loginThrottle.clearEmail(user.email());
    mailer.send(
        user.email(),
        "Your email address was changed",
        """
        Hello %s,

        Your account now uses %s instead of this address, and every device was logged out.

        If this was not you, contact support right away.
        """
            .formatted(user.displayName(), newEmail));
  }

  /**
   * Deletes the account and everything that belongs to it, and logs out everywhere. The last admin
   * cannot leave, so the application always has someone who can manage users.
   */
  @Transactional
  void deleteAccount(UUID userId, AccountDtos.DeleteAccountRequest request, String clientIp) {
    User user = checkPassword(userId, request.currentPassword(), clientIp);
    if (user.role() == Role.ADMIN && users.countByRole(Role.ADMIN) <= 1) {
      throw new ConflictException(
          "You are the only admin. Make someone else an admin before deleting your account.");
    }
    users.delete(userId);
    loginThrottle.clearEmail(user.email());
    endSessions(user.email(), null);
    // Listeners (the cart, ...) clean up after the transaction commits.
    events.publishEvent(new UserDeletedEvent(userId));
  }

  private User checkPassword(UUID userId, String password, String clientIp) {
    User user =
        users.findById(userId).orElseThrow(() -> new NotFoundException("Account not found."));
    if (loginThrottle.isLocked(user.email(), clientIp)) {
      throw new TooManyRequestsException("Too many failed attempts. Try again later.");
    }
    if (!passwordEncoder.matches(password, user.passwordHash())) {
      loginThrottle.recordFailure(user.email(), clientIp);
      throw new InvalidFieldException(CURRENT_PASSWORD, "The password is not correct.");
    }
    return user;
  }

  /** Sessions are indexed by the login name, which is the email address. */
  private void endSessions(String email, @Nullable String keep) {
    sessions.findByPrincipalName(email).keySet().stream()
        .filter(id -> !id.equals(keep))
        .forEach(sessions::deleteById);
  }

  private static String normalize(String email) {
    return email.trim().toLowerCase(Locale.ROOT);
  }

  private static ConflictException alreadyRegistered() {
    return new ConflictException("That email address is already registered.");
  }
}
