package com.example.app.mail;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Sends plain-text emails over SMTP ({@code spring.mail.*}): Mailpit locally, Amazon SES or any
 * other SMTP service in production.
 *
 * <p>Sending is best effort. When no SMTP host is configured, or the server refuses, the message is
 * dropped with a log line and the request that caused it still succeeds. The message body is never
 * logged, because it holds one-time links.
 */
@Service
public class Mailer {

  private static final Logger log = LoggerFactory.getLogger(Mailer.class);

  private final @Nullable JavaMailSender sender;
  private final MailSettings settings;

  Mailer(ObjectProvider<JavaMailSender> sender, MailSettings settings) {
    this.sender = sender.getIfAvailable();
    this.settings = settings;
  }

  /** A link into the frontend, such as {@code https://app.example.com/reset-password?token=…}. */
  public String link(String path, String token) {
    return UriComponentsBuilder.fromUriString(settings.linkBaseUrl())
        .path(path)
        .queryParam("token", token)
        .build()
        .toUriString();
  }

  /** A page of the frontend, such as {@code https://app.example.com/forgot-password}. */
  public String page(String path) {
    return UriComponentsBuilder.fromUriString(settings.linkBaseUrl())
        .path(path)
        .build()
        .toUriString();
  }

  public void send(String to, String subject, String text) {
    JavaMailSender mailSender = sender;
    if (mailSender == null
        || (mailSender instanceof JavaMailSenderImpl impl
            && !StringUtils.hasText(impl.getHost()))) {
      log.warn("No SMTP server configured (MAIL_HOST); dropped the email \"{}\"", subject);
      return;
    }
    SimpleMailMessage message = new SimpleMailMessage();
    message.setFrom(settings.from());
    message.setTo(to);
    message.setSubject(subject);
    message.setText(text);
    try {
      mailSender.send(message);
    } catch (MailException e) {
      log.error("Could not send the email \"{}\"", subject, e);
    }
  }
}
