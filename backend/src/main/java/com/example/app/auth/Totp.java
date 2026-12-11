package com.example.app.auth;

import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.OptionalLong;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Time-based one-time passwords (RFC 6238) as authenticator apps make them: HMAC-SHA1, a new
 * 6-digit code every 30 seconds. Small enough to keep in the project instead of adding a library.
 */
final class Totp {

  /** Bytes of shared secret (160 bits, the size RFC 4226 recommends for HMAC-SHA1). */
  static final int SECRET_BYTES = 20;

  static final int DIGITS = 6;

  private static final long STEP_SECONDS = 30;

  /** Accept the code before and after the current one, for clocks that are a little off. */
  private static final int ALLOWED_DRIFT_STEPS = 1;

  private static final char[] BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toCharArray();

  private Totp() {}

  /** The 30-second step {@code now} falls in. */
  static long step(Instant now) {
    return Math.floorDiv(now.getEpochSecond(), STEP_SECONDS);
  }

  /** The code for one step, with leading zeros. */
  static String code(byte[] secret, long step) {
    byte[] hash;
    try {
      Mac mac = Mac.getInstance("HmacSHA1");
      mac.init(new SecretKeySpec(secret, "HmacSHA1"));
      hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(step).array());
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("HmacSHA1 is always available", e);
    }
    // Dynamic truncation (RFC 4226, section 5.3).
    int offset = hash[hash.length - 1] & 0x0f;
    int binary =
        ((hash[offset] & 0x7f) << 24)
            | ((hash[offset + 1] & 0xff) << 16)
            | ((hash[offset + 2] & 0xff) << 8)
            | (hash[offset + 3] & 0xff);
    return String.format("%0" + DIGITS + "d", binary % 1_000_000);
  }

  /**
   * Checks a code against the steps around {@code now}.
   *
   * @return the step the code belongs to, or empty if it matches none
   */
  static OptionalLong verify(byte[] secret, String code, Instant now) {
    if (isCode(code)) {
      byte[] given = code.getBytes(StandardCharsets.US_ASCII);
      long current = step(now);
      for (long step = current - ALLOWED_DRIFT_STEPS;
          step <= current + ALLOWED_DRIFT_STEPS;
          step++) {
        // Constant-time comparison, so response times do not leak matching digits.
        if (MessageDigest.isEqual(given, code(secret, step).getBytes(StandardCharsets.US_ASCII))) {
          return OptionalLong.of(step);
        }
      }
    }
    return OptionalLong.empty();
  }

  /** Whether the text has the shape of a code (six digits). */
  static boolean isCode(String text) {
    return text.length() == DIGITS && text.chars().allMatch(c -> c >= '0' && c <= '9');
  }

  /** Base32 without padding (RFC 4648), the form authenticator apps take secrets in. */
  static String base32(byte[] bytes) {
    StringBuilder out = new StringBuilder((bytes.length * 8 + 4) / 5);
    int buffer = 0;
    int bits = 0;
    for (byte b : bytes) {
      buffer = (buffer << 8) | (b & 0xff);
      bits += 8;
      while (bits >= 5) {
        out.append(BASE32[(buffer >> (bits - 5)) & 0x1f]);
        bits -= 5;
      }
    }
    if (bits > 0) {
      out.append(BASE32[(buffer << (5 - bits)) & 0x1f]);
    }
    return out.toString();
  }

  /**
   * The {@code otpauth://} URI an authenticator app reads from a QR code.
   *
   * @param issuer the service name the app shows
   * @param account who the code is for, usually the email address
   */
  static String uri(String issuer, String account, byte[] secret) {
    String label = encode(issuer) + ":" + encode(account);
    return "otpauth://totp/"
        + label
        + "?secret="
        + base32(secret)
        + "&issuer="
        + encode(issuer)
        + "&algorithm=SHA1&digits="
        + DIGITS
        + "&period="
        + STEP_SECONDS;
  }

  private static String encode(String text) {
    // otpauth URIs want %20, not +, for spaces.
    return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
  }
}
