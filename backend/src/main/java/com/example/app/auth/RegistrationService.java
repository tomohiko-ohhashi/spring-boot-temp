package com.example.app.auth;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.common.ConflictException;
import com.example.app.common.ForbiddenException;
import com.example.app.common.Languages;
import com.example.app.common.Messages;
import com.example.app.notification.NotificationService;
import com.example.app.settings.Setting;
import com.example.app.settings.Settings;
import com.example.app.terms.TermsService;
import com.example.app.user.Role;
import com.example.app.user.User;
import com.example.app.user.UserMapper;
import java.util.Locale;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class RegistrationService {

  /** The welcome notification opens the notes, the first thing to try. */
  private static final String WELCOME_LINK = "/notes";

  private final UserMapper users;
  private final PasswordEncoder passwordEncoder;
  private final TermsService terms;
  private final NotificationService notifications;
  private final Messages messages;
  private final AuditLog audit;
  private final Settings settings;

  RegistrationService(
      UserMapper users,
      PasswordEncoder passwordEncoder,
      TermsService terms,
      NotificationService notifications,
      Messages messages,
      AuditLog audit,
      Settings settings) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.terms = terms;
    this.notifications = notifications;
    this.messages = messages;
    this.audit = audit;
    this.settings = settings;
  }

  /**
   * Creates the account, which agreed to the current terms (the request is only valid with {@code
   * acceptTerms}); its email address starts unverified.
   */
  @Transactional
  User register(AuthDtos.RegisterRequest request) {
    if (!settings.isOn(Setting.SIGN_UP_OPEN)) {
      throw new ForbiddenException("error.signUpClosed");
    }
    String email = request.email().trim().toLowerCase(Locale.ROOT);
    if (users.existsByEmail(email)) {
      throw alreadyRegistered();
    }
    User user;
    try {
      user =
          users.insert(
              email,
              request.displayName().trim(),
              passwordEncoder.encode(request.password()),
              Role.USER,
              // The language the page was shown in (the frontend sends it as Accept-Language).
              Languages.of(LocaleContextHolder.getLocale()));
    } catch (DuplicateKeyException e) {
      // Two sign-ups with the same email at once: the unique index decides.
      throw alreadyRegistered();
    }
    terms.acceptCurrent(user.id());
    audit
        .event(AuditAction.ACCOUNT_CREATED)
        .actor(user.id(), user.email())
        .target("user", user.id())
        .record();
    Locale locale = Languages.locale(user.locale());
    notifications.notify(
        user.id(),
        messages.get(locale, "notice.welcome.title", user.displayName()),
        messages.get(locale, "notice.welcome.body"),
        WELCOME_LINK);
    return user;
  }

  private static ConflictException alreadyRegistered() {
    return new ConflictException("error.emailTaken");
  }
}
