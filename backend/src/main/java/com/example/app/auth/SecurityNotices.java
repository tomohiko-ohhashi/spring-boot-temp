package com.example.app.auth;

import com.example.app.common.Languages;
import com.example.app.common.Messages;
import com.example.app.mail.Mailer;
import com.example.app.notification.NotificationService;
import com.example.app.user.User;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * "Something changed on your account" (password, two-factor authentication, passkeys): an in-app
 * notification and an email, both in the user's language. The words are {@code notice.<name>.title}
 * and {@code notice.<name>.body} in {@code messages.properties}.
 */
@Component
class SecurityNotices {

  private static final String ACCOUNT_PAGE = "/account";
  private static final String FORGOT_PASSWORD_PATH = "/forgot-password";

  private final NotificationService notifications;
  private final Mailer mailer;
  private final Messages messages;

  SecurityNotices(NotificationService notifications, Mailer mailer, Messages messages) {
    this.notifications = notifications;
    this.mailer = mailer;
    this.messages = messages;
  }

  void send(User user, String name, Object... arguments) {
    Locale locale = Languages.locale(user.locale());
    String title = "notice." + name + ".title";
    String body = "notice." + name + ".body";
    notifications.notify(
        user.id(),
        messages.get(locale, title, arguments),
        messages.get(locale, body, arguments),
        ACCOUNT_PAGE);
    mailer.send(
        user.email(),
        locale,
        Messages.of(title, arguments),
        "security-notice",
        Map.of(
            "name", user.displayName(),
            "message", Messages.of(body, arguments),
            "resetUrl", mailer.page(FORGOT_PASSWORD_PATH)));
  }
}
