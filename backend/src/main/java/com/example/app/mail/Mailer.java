package com.example.app.mail;

import com.example.app.common.Messages;
import com.example.app.mail.MailTemplates.Rendered;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Sends emails over SMTP ({@code spring.mail.*}): Mailpit locally, Amazon SES or any other SMTP
 * service in production. Every email has an HTML part and a plain-text part, both rendered from
 * {@code templates/mail/<template>.html} and {@code .txt}.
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
  private final Messages messages;
  private final MailTemplates templates;

  Mailer(ObjectProvider<JavaMailSender> sender, MailSettings settings, Messages messages) {
    this.sender = sender.getIfAvailable();
    this.settings = settings;
    this.messages = messages;
    this.templates = new MailTemplates(messages);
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

  /**
   * Renders {@code template} with {@code model} in {@code locale} (the recipient's {@code
   * users.locale}) and sends it. Model values made with {@link Messages#of} are put into words in
   * that language. Every template also gets {@code subject}, {@code appName}, {@code siteUrl} and
   * {@code to} (the recipient).
   */
  public void send(
      String to,
      Locale locale,
      MessageSourceResolvable subjectMessage,
      String template,
      Map<String, ?> model) {
    String subject = messages.get(locale, subjectMessage);
    Map<String, Object> variables = new HashMap<>();
    model.forEach((name, value) ->
        variables.put(
            name,
            value instanceof MessageSourceResolvable text ? messages.get(locale, text) : value));
    variables.put("subject", subject);
    variables.put("appName", settings.appName());
    variables.put("siteUrl", page("/"));
    variables.put("to", to);
    // Rendered even when nothing is sent, so a broken template shows up in tests and locally.
    Rendered body = templates.render(template, locale, variables);

    JavaMailSender mailSender = sender;
    if (mailSender == null
        || (mailSender instanceof JavaMailSenderImpl impl
            && !StringUtils.hasText(impl.getHost()))) {
      log.warn("No SMTP server configured (MAIL_HOST); dropped the email \"{}\"", subject);
      return;
    }
    try {
      MimeMessage message = mailSender.createMimeMessage();
      MimeMessageHelper helper =
          new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
      helper.setFrom(settings.from(), settings.appName());
      helper.setTo(to);
      helper.setSubject(subject);
      helper.setText(body.text(), body.html());
      mailSender.send(message);
    } catch (MailException | MessagingException | UnsupportedEncodingException e) {
      log.error("Could not send the email \"{}\"", subject, e);
    }
  }
}
