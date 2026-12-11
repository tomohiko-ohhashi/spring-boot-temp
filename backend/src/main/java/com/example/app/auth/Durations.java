package com.example.app.auth;

import java.time.Duration;

/** Human-readable durations for email text. */
final class Durations {

  private Durations() {}

  /** "24 hours", "1 hour", "30 minutes". */
  static String describe(Duration duration) {
    long hours = duration.toHours();
    if (hours >= 1 && duration.equals(Duration.ofHours(hours))) {
      return hours == 1 ? "1 hour" : hours + " hours";
    }
    long minutes = Math.max(1, duration.toMinutes());
    return minutes == 1 ? "1 minute" : minutes + " minutes";
  }
}
