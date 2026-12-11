package com.example.app.common;

import java.time.Duration;
import org.jspecify.annotations.Nullable;

/** Thrown when the same action is repeated sooner than allowed. Answered with 429. */
public class TooManyRequestsException extends RuntimeException {

  private final @Nullable Duration retryAfter;

  public TooManyRequestsException(String message) {
    this(message, null);
  }

  /**
   * @param retryAfter how long to wait, sent as {@code Retry-After} (rounded up to whole seconds)
   */
  public TooManyRequestsException(String message, @Nullable Duration retryAfter) {
    super(message);
    this.retryAfter = retryAfter;
  }

  public @Nullable Duration retryAfter() {
    return retryAfter;
  }
}
