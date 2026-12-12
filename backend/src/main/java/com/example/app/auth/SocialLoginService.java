package com.example.app.auth;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.common.ConflictException;
import com.example.app.common.NotFoundException;
import com.example.app.user.User;
import com.example.app.user.UserMapper;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Decides who a social login is. The rules keep one person's account from being reached through
 * someone else's account at a provider:
 *
 * <ul>
 *   <li>A provider account that is linked logs in as its user.
 *   <li>One that is not linked makes a new account, but only with a verified email address that
 *       nobody here has yet. It is never linked to an existing account by matching the address:
 *       that user logs in as usual and links it from the account page.
 * </ul>
 */
@Service
class SocialLoginService {

  /** Display names are at most this long (users.display_name). */
  private static final int NAME_LENGTH = 100;

  private final UserIdentityMapper identities;
  private final UserMapper users;
  private final PasskeyMapper passkeys;
  private final RegistrationService registration;
  private final SecurityNotices notices;
  private final SocialClients clients;
  private final AuditLog audit;
  private final Clock clock;

  SocialLoginService(
      UserIdentityMapper identities,
      UserMapper users,
      PasskeyMapper passkeys,
      RegistrationService registration,
      SecurityNotices notices,
      SocialClients clients,
      AuditLog audit,
      Clock clock) {
    this.identities = identities;
    this.users = users;
    this.passkeys = passkeys;
    this.registration = registration;
    this.notices = notices;
    this.clients = clients;
    this.audit = audit;
    this.clock = clock;
  }

  /** The user to log in as, made now if the provider account is new here. */
  @Transactional
  User logIn(SocialProfile profile) {
    Instant now = clock.instant();
    Optional<UserIdentity> linked = identities.find(profile.provider().id(), profile.subject());
    User user;
    if (linked.isPresent()) {
      user = users.findById(linked.get().userId()).orElseThrow();
      identities.recordUse(profile.provider().id(), profile.subject(), profile.email(), now);
    } else {
      String email = profile.email();
      if (email == null) {
        throw new SocialLoginException(SocialLoginException.Reason.NO_EMAIL);
      }
      if (users.existsByEmail(email)) {
        throw new SocialLoginException(SocialLoginException.Reason.EMAIL_TAKEN);
      }
      user =
          registration.registerSocial(email, displayName(profile, email), profile.provider(), now);
      insert(user.id(), profile, now);
    }
    if (!user.enabled()) {
      throw new SocialLoginException(SocialLoginException.Reason.DISABLED);
    }
    return user;
  }

  /** Links the provider account to a logged-in user, who can then log in with it. */
  @Transactional
  void link(UUID userId, SocialProfile profile) {
    String provider = profile.provider().id();
    Optional<UserIdentity> existing = identities.find(provider, profile.subject());
    if (existing.isPresent()) {
      if (!existing.get().userId().equals(userId)) {
        throw new SocialLoginException(SocialLoginException.Reason.IN_USE);
      }
      return; // linked already
    }
    if (identities.findByUserId(userId).stream().anyMatch(i -> i.provider().equals(provider))) {
      throw new SocialLoginException(SocialLoginException.Reason.ALREADY_LINKED);
    }
    User user = users.findById(userId).orElseThrow();
    insert(userId, profile, clock.instant());
    audit
        .event(AuditAction.SOCIAL_LOGIN_LINKED)
        .actor(user.id(), user.email())
        .detail("provider", provider)
        .record();
    notices.send(user, "socialLoginLinked", clients.displayName(profile.provider()));
  }

  /**
   * @throws ConflictException when it is the only way left to log in
   */
  @Transactional
  void unlink(UUID userId, SocialProvider provider) {
    User user =
        users.findById(userId).orElseThrow(() -> new NotFoundException("error.notFound.account"));
    List<UserIdentity> linked = identities.findByUserId(userId);
    if (linked.stream().noneMatch(i -> i.provider().equals(provider.id()))) {
      throw new NotFoundException("error.social.notLinked");
    }
    boolean otherWayIn =
        user.passwordHash() != null
            || linked.size() > 1
            || !passkeys.findByUserId(userId).isEmpty();
    if (!otherWayIn) {
      throw new ConflictException("error.social.lastSignInMethod");
    }
    identities.delete(userId, provider.id());
    audit
        .event(AuditAction.SOCIAL_LOGIN_UNLINKED)
        .actor(user.id(), user.email())
        .detail("provider", provider.id())
        .record();
    notices.send(user, "socialLoginUnlinked", clients.displayName(provider));
  }

  @Transactional(readOnly = true)
  List<UserIdentity> linked(UUID userId) {
    return identities.findByUserId(userId);
  }

  private void insert(UUID userId, SocialProfile profile, Instant now) {
    try {
      identities.insert(
          new UserIdentity(
              profile.provider().id(), profile.subject(), userId, profile.email(), now, now));
    } catch (DuplicateKeyException e) {
      // The same provider account, linked at the same moment somewhere else.
      throw new SocialLoginException(SocialLoginException.Reason.IN_USE);
    }
  }

  private static String displayName(SocialProfile profile, String email) {
    String name = profile.name();
    if (name == null || name.isBlank()) {
      name = email.substring(0, email.indexOf('@'));
    }
    name = name.strip();
    return name.length() > NAME_LENGTH ? name.substring(0, NAME_LENGTH) : name;
  }
}
