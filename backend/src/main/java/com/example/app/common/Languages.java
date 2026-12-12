package com.example.app.common;

import java.util.List;
import java.util.Locale;
import org.springframework.context.i18n.LocaleContextHolder;

/**
 * The languages the app speaks, as the language tags stored in {@code users.locale} ("en", "ja").
 * The frontend lists the same ones in src/i18n/config.ts; add a language to both, plus a {@code
 * messages_<tag>.properties} next to {@code messages.properties}.
 */
public final class Languages {

  /** Every supported language tag, the default first. */
  public static final List<String> SUPPORTED = List.of("en", "ja");

  /** For a request that asks for none of the supported languages. */
  public static final String DEFAULT = "en";

  /** {@link #SUPPORTED} as a regular expression, for {@code @Pattern}. */
  public static final String PATTERN = "en|ja";

  private Languages() {}

  /**
   * The supported language for a locale, e.g. the request's Accept-Language: "ja-JP" is "ja",
   * anything unsupported is {@link #DEFAULT}.
   */
  public static String of(Locale locale) {
    String language = locale.getLanguage();
    return SUPPORTED.contains(language) ? language : DEFAULT;
  }

  /** The locale for a stored language tag such as {@code users.locale}. */
  public static Locale locale(String language) {
    return Locale.forLanguageTag(SUPPORTED.contains(language) ? language : DEFAULT);
  }

  /**
   * The language of the current request (its Accept-Language, which the frontend sets to the page's
   * language), narrowed to a supported one.
   */
  public static Locale current() {
    return locale(of(LocaleContextHolder.getLocale()));
  }
}
