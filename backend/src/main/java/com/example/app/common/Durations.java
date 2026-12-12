package com.example.app.common;

import java.time.Duration;
import org.springframework.context.MessageSourceResolvable;

/**
 * Durations for people ("24 hours", "24時間"), as message arguments: Spring resolves a {@link
 * MessageSourceResolvable} argument in the same language as the message around it.
 */
public final class Durations {

  private Durations() {}

  /** A configured length such as a link's lifetime: whole hours as hours, else minutes. */
  public static MessageSourceResolvable describe(Duration duration) {
    long hours = duration.toHours();
    if (hours >= 1 && duration.equals(Duration.ofHours(hours))) {
      return words("duration.hours", hours);
    }
    return words("duration.minutes", Math.max(1, duration.toMinutes()));
  }

  /**
   * How long to wait, rounded up so the user never comes back too early: seconds under a minute,
   * minutes under an hour, else hours.
   */
  public static MessageSourceResolvable roundedUp(Duration wait) {
    long seconds = Math.max(1, (wait.toMillis() + 999) / 1000);
    if (seconds < 60) {
      return words("duration.seconds", seconds);
    }
    long minutes = (seconds + 59) / 60;
    if (minutes < 60) {
      return words("duration.minutes", minutes);
    }
    return words("duration.hours", (minutes + 59) / 60);
  }

  private static MessageSourceResolvable words(String code, long amount) {
    return Messages.of(code, amount);
  }
}
