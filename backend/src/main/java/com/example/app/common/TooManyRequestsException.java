package com.example.app.common;

import java.time.Duration;
import org.jspecify.annotations.Nullable;

/** Thrown when the same action is repeated sooner than allowed. Answered with 429. */
public class TooManyRequestsException extends LocalizedException {

  private final @Nullable Duration retryAfter;

  /**
   * @param code the key in {@code messages.properties}
   */
  public TooManyRequestsException(String code) {
    super(code);
    this.retryAfter = null;
  }

  /**
   * @param retryAfter how long to wait, sent as {@code Retry-After} (rounded up to whole seconds)
   * @param code the key in {@code messages.properties}
   */
  public TooManyRequestsException(Duration retryAfter, String code, Object... arguments) {
    super(code, arguments);
    this.retryAfter = retryAfter;
  }

  public @Nullable Duration retryAfter() {
    return retryAfter;
  }
}
