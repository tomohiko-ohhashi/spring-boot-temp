package com.example.app.settings;

import com.example.app.common.InvalidFieldException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * Every setting admins can change on the settings screen. The table only holds values that differ
 * from the default here, so a new setting is one constant (no migration), and a removed one leaves
 * a row that is simply ignored.
 *
 * <p>Read them through {@link Settings}. Put something here only if admins should change it without
 * a deploy; anything that differs between environments or is secret belongs in application.yaml.
 */
public enum Setting {
  SIGN_UP_OPEN(
      "sign-up.open",
      Type.BOOLEAN,
      "true",
      "Anyone can create an account. Off: the sign-up page says sign-up is closed; existing users"
          + " still log in."),
  ANNOUNCEMENT(
      "announcement",
      Type.TEXT,
      "",
      "One line shown at the top of every page, such as planned maintenance. Empty: nothing is"
          + " shown."),
  ATTACHMENTS_PER_NOTE(
      "notes.attachments-per-note", Type.INTEGER, "10", "How many files one note may have.");

  /** Longest text value. */
  public static final int MAX_TEXT_LENGTH = 200;

  /** Range of integer values. */
  public static final int MIN_INTEGER = 0;

  public static final int MAX_INTEGER = 1000;

  /** How a value is written: {@code true}/{@code false}, a whole number, or one line of text. */
  public enum Type {
    BOOLEAN,
    INTEGER,
    TEXT
  }

  private final String key;
  private final Type type;
  private final String defaultValue;
  private final String description;

  Setting(String key, Type type, String defaultValue, String description) {
    this.key = key;
    this.type = type;
    this.defaultValue = defaultValue;
    this.description = description;
  }

  /** The name in the table and the API, e.g. {@code sign-up.open}. */
  public String key() {
    return key;
  }

  public Type type() {
    return type;
  }

  public String defaultValue() {
    return defaultValue;
  }

  public String description() {
    return description;
  }

  public static Optional<Setting> forKey(String key) {
    return Arrays.stream(values()).filter(s -> s.key.equals(key)).findFirst();
  }

  /**
   * The value as it is stored: {@code true}/{@code false}, a number without leading zeros, or
   * trimmed text.
   *
   * @throws InvalidFieldException (field {@code value}) when it does not fit the type
   */
  public String normalize(String value) {
    String trimmed = value.strip();
    return switch (type) {
      case BOOLEAN -> {
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (!lower.equals("true") && !lower.equals("false")) {
          throw invalid("error.setting.boolean");
        }
        yield lower;
      }
      case INTEGER -> {
        int number;
        try {
          number = Integer.parseInt(trimmed);
        } catch (NumberFormatException e) {
          throw invalid("error.setting.integer");
        }
        if (number < MIN_INTEGER || number > MAX_INTEGER) {
          throw invalid("error.setting.range", MIN_INTEGER, MAX_INTEGER);
        }
        yield Integer.toString(number);
      }
      case TEXT -> {
        if (trimmed.length() > MAX_TEXT_LENGTH) {
          throw invalid("error.setting.tooLong", MAX_TEXT_LENGTH);
        }
        if (trimmed.chars().anyMatch(Character::isISOControl)) {
          throw invalid("error.setting.oneLine");
        }
        yield trimmed;
      }
    };
  }

  private static InvalidFieldException invalid(String code, Object... arguments) {
    return new InvalidFieldException("value", code, arguments);
  }
}
