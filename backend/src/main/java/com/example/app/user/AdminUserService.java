package com.example.app.user;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.auth.AccountDtos.SessionResponse;
import com.example.app.auth.DeviceSessions;
import com.example.app.auth.MfaService;
import com.example.app.auth.PasswordResetService;
import com.example.app.common.ConflictException;
import com.example.app.common.LikePatterns;
import com.example.app.common.NotFoundException;
import com.example.app.common.TooManyRequestsException;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Changes admins make to other users. A user's permissions live in their session, so every change
 * logs them out; they get the new permissions (or no access) at their next login.
 */
@Service
class AdminUserService {

  private final UserMapper users;
  private final DeviceSessions deviceSessions;
  private final PasswordResetService passwordReset;
  private final MfaService mfa;
  private final Clock clock;
  private final AuditLog audit;

  AdminUserService(
      UserMapper users,
      DeviceSessions deviceSessions,
      PasswordResetService passwordReset,
      MfaService mfa,
      Clock clock,
      AuditLog audit) {
    this.users = users;
    this.deviceSessions = deviceSessions;
    this.passwordReset = passwordReset;
    this.mfa = mfa;
    this.clock = clock;
    this.audit = audit;
  }

  @Transactional(readOnly = true)
  List<User> search(UserSearch search, int limit, long offset) {
    return users.findPage(filter(search), limit, offset);
  }

  @Transactional(readOnly = true)
  long count(UserSearch search) {
    return users.count(filter(search));
  }

  @Transactional(readOnly = true)
  User get(UUID userId) {
    return users.findById(userId).orElseThrow(this::notFound);
  }

  /** The user's logged-in devices; none is "current" from the admin's point of view. */
  List<SessionResponse> sessions(User user) {
    return deviceSessions.list(user.email(), null);
  }

  /** Logs the user out everywhere, e.g. after a lost phone. Use the account page for yourself. */
  void endSessions(UUID actorId, UUID userId) {
    User user = find(actorId, userId, "Use the account page to log out your own devices.");
    deviceSessions.endAllExcept(user.email(), null);
    targeting(AuditAction.USER_SESSIONS_ENDED, user).record();
  }

  /**
   * Emails the user a reset link. Admins never set or see passwords: the user chooses a new one, so
   * nobody else ever knows it.
   */
  @Transactional
  void sendPasswordReset(UUID actorId, UUID userId) {
    User user = find(actorId, userId, "Use the account page to change your own password.");
    if (!user.enabled()) {
      throw new ConflictException("This user is disabled. Enable them first.");
    }
    if (!passwordReset.sendLink(user)) {
      throw new TooManyRequestsException("A link was sent a moment ago. Try again later.");
    }
    targeting(AuditAction.USER_PASSWORD_RESET_SENT, user).record();
  }

  /** Whether the user logs in with a second factor. */
  boolean mfaEnabled(User user) {
    return mfa.isEnabled(user.id());
  }

  /**
   * Turns off two-factor authentication for a user who lost their app and backup codes. Logs them
   * out everywhere, so whoever might hold the lost phone's session has to log in again.
   */
  @Transactional
  void turnOffMfa(UUID actorId, UUID userId) {
    User user = find(actorId, userId, "Use the account page for your own two-factor settings.");
    mfa.turnOffForUser(user);
    deviceSessions.endAllExcept(user.email(), null);
  }

  @Transactional
  User changeRole(UUID actorId, UUID userId, Role role) {
    User user = find(actorId, userId, "You cannot change your own role.");
    if (user.role() == role) {
      return user;
    }
    if (user.role() == Role.ADMIN) {
      ensureNotLastAdmin();
    }
    User updated = users.updateRole(userId, role, clock.instant()).orElseThrow(this::notFound);
    deviceSessions.endAllExcept(user.email(), null);
    targeting(AuditAction.USER_ROLE_CHANGED, user)
        .detail("from", user.role())
        .detail("to", role)
        .record();
    return updated;
  }

  @Transactional
  User setEnabled(UUID actorId, UUID userId, boolean enabled) {
    User user = find(actorId, userId, "You cannot disable yourself.");
    if (user.enabled() == enabled) {
      return user;
    }
    if (!enabled && user.role() == Role.ADMIN) {
      ensureNotLastAdmin();
    }
    User updated =
        users.updateEnabled(userId, enabled, clock.instant()).orElseThrow(this::notFound);
    if (!enabled) {
      deviceSessions.endAllExcept(user.email(), null);
    }
    targeting(enabled ? AuditAction.USER_ENABLED : AuditAction.USER_DISABLED, user).record();
    return updated;
  }

  /** An event about the user, with their email: the user may be deleted later. */
  private AuditLog.Event targeting(AuditAction action, User user) {
    return audit.event(action).target("user", user.id()).detail("email", user.email());
  }

  private User find(UUID actorId, UUID userId, String selfMessage) {
    if (actorId.equals(userId)) {
      throw new ConflictException(selfMessage);
    }
    return users.findById(userId).orElseThrow(this::notFound);
  }

  /** Someone must always be able to manage users. */
  private void ensureNotLastAdmin() {
    if (users.countEnabledByRole(Role.ADMIN) <= 1) {
      throw new ConflictException("This is the last admin. Make someone else an admin first.");
    }
  }

  private static UserMapper.UserFilter filter(UserSearch search) {
    return new UserMapper.UserFilter(
        LikePatterns.contains(search.q()), search.role(), search.enabled());
  }

  private NotFoundException notFound() {
    return new NotFoundException("User not found.");
  }
}
