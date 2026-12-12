package com.example.app.auth;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.auth.EmailTokenMapper.ConsumedToken;
import com.example.app.common.ConflictException;
import com.example.app.common.Durations;
import com.example.app.common.InvalidFieldException;
import com.example.app.common.InvalidLinkException;
import com.example.app.common.Languages;
import com.example.app.common.Messages;
import com.example.app.common.NotFoundException;
import com.example.app.common.TooManyRequestsException;
import com.example.app.config.SecurityProperties;
import com.example.app.mail.Mailer;
import com.example.app.notification.NotificationService;
import com.example.app.user.Role;
import com.example.app.user.User;
import com.example.app.user.UserDeletedEvent;
import com.example.app.user.UserMapper;
import java.time.Clock;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What a logged-in user can change about their own account.
 *
 * <p>Every sensitive change asks for the current password (see {@link CurrentPasswordCheck}).
 */
@Service
class AccountService {

  /** Frontend page that reads the token from the email change link. */
  static final String EMAIL_CHANGE_LINK_PATH = "/confirm-email-change";

  /** Where in-app security notices point: the page with these settings. */
  private static final String ACCOUNT_PAGE = "/account";

  private final UserMapper users;
  private final EmailTokens tokens;
  private final Mailer mailer;
  private final NotificationService notifications;
  private final SecurityNotices notices;
  private final Messages messages;
  private final PasswordEncoder passwordEncoder;
  private final CurrentPasswordCheck passwordCheck;
  private final LoginThrottle loginThrottle;
  private final DeviceSessions deviceSessions;
  private final ApplicationEventPublisher events;
  private final SecurityProperties properties;
  private final Clock clock;
  private final AuditLog audit;

  AccountService(
      UserMapper users,
      EmailTokens tokens,
      Mailer mailer,
      NotificationService notifications,
      SecurityNotices notices,
      Messages messages,
      PasswordEncoder passwordEncoder,
      CurrentPasswordCheck passwordCheck,
      LoginThrottle loginThrottle,
      DeviceSessions deviceSessions,
      ApplicationEventPublisher events,
      SecurityProperties properties,
      Clock clock,
      AuditLog audit) {
    this.users = users;
    this.tokens = tokens;
    this.mailer = mailer;
    this.notifications = notifications;
    this.notices = notices;
    this.messages = messages;
    this.passwordEncoder = passwordEncoder;
    this.passwordCheck = passwordCheck;
    this.loginThrottle = loginThrottle;
    this.deviceSessions = deviceSessions;
    this.events = events;
    this.properties = properties;
    this.clock = clock;
    this.audit = audit;
  }

  @Transactional
  User updateProfile(UUID userId, AccountDtos.UpdateProfileRequest request) {
    return users
        .updateDisplayName(userId, request.displayName().trim(), clock.instant())
        .orElseThrow(() -> new NotFoundException("error.notFound.account"));
  }

  @Transactional
  User updateLocale(UUID userId, AccountDtos.UpdateLocaleRequest request) {
    return users
        .updateLocale(userId, request.locale(), clock.instant())
        .orElseThrow(() -> new NotFoundException("error.notFound.account"));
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
    User user = passwordCheck.check(userId, request.currentPassword(), clientIp);
    users.changePassword(userId, passwordEncoder.encode(request.newPassword()), clock.instant());
    deviceSessions.endAllExcept(user.email(), currentSessionId);
    audit.event(AuditAction.PASSWORD_CHANGED).target("user", userId).record();
    notices.send(user, "passwordChanged");
  }

  /**
   * Sends a confirmation link to the new address. Nothing changes until it is opened, so a typo
   * cannot lock the user out.
   */
  @Transactional
  void requestEmailChange(UUID userId, AccountDtos.ChangeEmailRequest request, String clientIp) {
    User user = passwordCheck.check(userId, request.currentPassword(), clientIp);
    String newEmail = normalize(request.newEmail());
    if (newEmail.equals(user.email())) {
      throw new InvalidFieldException("newEmail", "error.sameEmail");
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
            .orElseThrow(() -> new TooManyRequestsException("error.linkJustSent"));
    mailer.send(
        newEmail,
        Languages.locale(user.locale()),
        Messages.of("mail.confirmNewEmail.subject"),
        "confirm-new-email",
        Map.of(
            "name", user.displayName(),
            "link", mailer.link(EMAIL_CHANGE_LINK_PATH, token),
            "expiresIn", Durations.describe(properties.emailVerificationTtl()),
            "currentEmail", user.email()));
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
    deviceSessions.endAllExcept(user.email(), null);
    loginThrottle.clearEmail(user.email());
    // Confirmed from the emailed link, perhaps on a device where the user is not logged in.
    audit
        .event(AuditAction.EMAIL_CHANGED)
        .actor(user.id(), user.email())
        .target("user", user.id())
        .detail("from", user.email())
        .detail("to", newEmail)
        .record();
    Locale locale = Languages.locale(user.locale());
    notifications.notify(
        user.id(),
        messages.get(locale, "notice.emailChanged.title"),
        messages.get(locale, "notice.emailChanged.body", newEmail),
        ACCOUNT_PAGE);
    mailer.send(
        user.email(),
        locale,
        Messages.of("notice.emailChanged.title"),
        "email-changed",
        Map.of("name", user.displayName(), "newEmail", newEmail));
  }

  /**
   * Deletes the account and everything that belongs to it, and logs out everywhere. The last admin
   * cannot leave, so the application always has someone who can manage users.
   */
  @Transactional
  void deleteAccount(UUID userId, AccountDtos.DeleteAccountRequest request, String clientIp) {
    User user = passwordCheck.check(userId, request.currentPassword(), clientIp);
    if (user.role() == Role.ADMIN && users.countEnabledByRole(Role.ADMIN) <= 1) {
      throw new ConflictException("error.account.onlyAdmin");
    }
    users.delete(userId);
    audit
        .event(AuditAction.ACCOUNT_DELETED)
        .target("user", userId)
        .detail("email", user.email())
        .record();
    loginThrottle.clearEmail(user.email());
    deviceSessions.endAllExcept(user.email(), null);
    // Listeners (the cart, ...) clean up after the transaction commits.
    events.publishEvent(new UserDeletedEvent(userId));
  }

  private static String normalize(String email) {
    return email.trim().toLowerCase(Locale.ROOT);
  }

  private static ConflictException alreadyRegistered() {
    return new ConflictException("error.emailTaken");
  }
}
