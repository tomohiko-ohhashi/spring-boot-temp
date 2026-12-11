package com.example.app.user;

import com.example.app.auth.DeviceSessions;
import com.example.app.common.ConflictException;
import com.example.app.common.NotFoundException;
import java.time.Clock;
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
  private final Clock clock;

  AdminUserService(UserMapper users, DeviceSessions deviceSessions, Clock clock) {
    this.users = users;
    this.deviceSessions = deviceSessions;
    this.clock = clock;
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
    return updated;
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

  private NotFoundException notFound() {
    return new NotFoundException("User not found.");
  }
}
