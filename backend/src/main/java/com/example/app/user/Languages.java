package com.example.app.user;

import java.util.List;
import java.util.Locale;

/**
 * The languages the app speaks, as the language tags stored in {@code users.locale} ("en", "ja").
 * The frontend lists the same ones in src/i18n/config.ts; add a language to both.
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
}
