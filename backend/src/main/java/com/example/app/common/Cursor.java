package com.example.app.common;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Encodes a sort position as an opaque, URL-safe string. Clients must not build or parse it, so the
 * format can change. Holds no secrets: it only says where a list stopped.
 */
public final class Cursor {

  private Cursor() {}

  /** A row's place in a list sorted by (timestamp, id). */
  public record Position(Instant timestamp, UUID id) {}

  static String encode(Position position) {
    String raw = position.timestamp() + "|" + position.id();
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
  }

  /** Null for the first page. */
  public static @Nullable Position decode(@Nullable String cursor) {
    if (cursor == null || cursor.isBlank()) {
      return null;
    }
    try {
      String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
      int separator = raw.indexOf('|');
      if (separator < 0) {
        throw new InvalidCursorException();
      }
      return new Position(
          Instant.parse(raw.substring(0, separator)),
          UUID.fromString(raw.substring(separator + 1)));
    } catch (IllegalArgumentException | DateTimeParseException e) {
      throw new InvalidCursorException();
    }
  }
}
