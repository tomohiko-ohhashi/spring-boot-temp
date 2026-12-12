package com.example.app.common;

import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.stereotype.Component;

/**
 * Text for people, from {@code src/main/resources/messages.properties} (English) and {@code
 * messages_ja.properties}. Error details follow the request's language; emails and notifications
 * follow the recipient's {@code users.locale}, since they are read later and elsewhere.
 */
@Component
public class Messages {

  private final MessageSource source;

  public Messages(MessageSource source) {
    this.source = source;
  }

  /**
   * A message to put into words later, in the reader's language: an argument of another message, or
   * a value in an email's model.
   */
  public static MessageSourceResolvable of(String code, Object... arguments) {
    return new DefaultMessageSourceResolvable(new String[] {code}, arguments);
  }

  /** {@code code} in the current request's language. */
  public String get(String code, Object... arguments) {
    return get(Languages.current(), code, arguments);
  }

  public String get(Locale locale, String code, Object... arguments) {
    return source.getMessage(code, arguments, locale);
  }

  /** A {@link LocalizedException} (or any other resolvable) in the current request's language. */
  public String get(MessageSourceResolvable resolvable) {
    return get(Languages.current(), resolvable);
  }

  public String get(Locale locale, MessageSourceResolvable resolvable) {
    return source.getMessage(resolvable, locale);
  }
}
