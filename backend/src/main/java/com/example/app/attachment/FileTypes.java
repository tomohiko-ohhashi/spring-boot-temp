package com.example.app.attachment;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * The kinds of file that may be attached, by extension, and a check of their first bytes so a file
 * cannot claim to be something it is not (an HTML page named {@code cat.png}). The content type
 * served on download comes from here, never from what the browser sent.
 */
final class FileTypes {

  /** Bytes read from the start of a file for {@link Kind#matches}. */
  static final int HEAD_LENGTH = 8192;

  /** An allowed kind of file. */
  record Kind(String contentType, boolean inline, Predicate<byte[]> matches) {}

  private static final Kind PNG =
      new Kind("image/png", true, startsWith(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A));
  private static final Kind JPEG = new Kind("image/jpeg", true, startsWith(0xFF, 0xD8, 0xFF));
  private static final Kind GIF = new Kind("image/gif", true, FileTypes::isGif);
  private static final Kind WEBP = new Kind("image/webp", true, FileTypes::isWebp);
  private static final Kind PDF =
      new Kind("application/pdf", false, startsWith('%', 'P', 'D', 'F'));
  private static final Kind TEXT = new Kind("text/plain", false, FileTypes::isText);
  private static final Kind CSV = new Kind("text/csv", false, FileTypes::isText);
  private static final Kind MARKDOWN = new Kind("text/markdown", false, FileTypes::isText);

  // No SVG or HTML: a browser would run scripts in them.
  private static final Map<String, Kind> BY_EXTENSION =
      Map.of(
          "png", PNG,
          "jpg", JPEG,
          "jpeg", JPEG,
          "gif", GIF,
          "webp", WEBP,
          "pdf", PDF,
          "txt", TEXT,
          "csv", CSV,
          "md", MARKDOWN);

  /** For error messages and the frontend's file picker. */
  static final List<String> EXTENSIONS = BY_EXTENSION.keySet().stream().sorted().toList();

  private FileTypes() {}

  static Optional<Kind> forFileName(String fileName) {
    int dot = fileName.lastIndexOf('.');
    if (dot < 0) {
      return Optional.empty();
    }
    return Optional.ofNullable(
        BY_EXTENSION.get(fileName.substring(dot + 1).toLowerCase(Locale.ROOT)));
  }

  private static Predicate<byte[]> startsWith(int... signature) {
    return head -> {
      if (head.length < signature.length) {
        return false;
      }
      for (int i = 0; i < signature.length; i++) {
        if ((head[i] & 0xFF) != signature[i]) {
          return false;
        }
      }
      return true;
    };
  }

  private static boolean isGif(byte[] head) {
    String start = ascii(head, 0, 6);
    return start.equals("GIF87a") || start.equals("GIF89a");
  }

  private static boolean isWebp(byte[] head) {
    return ascii(head, 0, 4).equals("RIFF") && ascii(head, 8, 4).equals("WEBP");
  }

  /** Text has no NUL bytes; that is enough to keep binaries out. */
  private static boolean isText(byte[] head) {
    for (byte b : head) {
      if (b == 0) {
        return false;
      }
    }
    return true;
  }

  private static String ascii(byte[] head, int from, int length) {
    if (head.length < from + length) {
      return "";
    }
    return new String(Arrays.copyOfRange(head, from, from + length), StandardCharsets.US_ASCII);
  }
}
