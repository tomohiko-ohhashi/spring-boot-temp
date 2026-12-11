package com.example.app.integration.webhook;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Signatures as the <a href="https://www.standardwebhooks.com/">Standard Webhooks</a> spec defines
 * them, which many providers follow: HMAC-SHA256 over {@code id.timestamp.body}, sent as {@code
 * webhook-signature: v1,<base64>} next to {@code webhook-id} and {@code webhook-timestamp}.
 */
final class WebhookSignature {

  private static final String SECRET_PREFIX = "whsec_";
  private static final String VERSION = "v1,";

  private final byte[] key;

  /**
   * @param secret {@code whsec_<base64>} as Standard Webhooks senders hand it out, or any other
   *     string (its UTF-8 bytes are the key)
   */
  WebhookSignature(String secret) {
    this.key =
        secret.startsWith(SECRET_PREFIX)
            ? Base64.getDecoder().decode(secret.substring(SECRET_PREFIX.length()))
            : secret.getBytes(StandardCharsets.UTF_8);
    if (key.length < 16) {
      throw new IllegalArgumentException("A webhook secret needs at least 16 bytes");
    }
  }

  /** The {@code webhook-signature} value for a message (what a sender computes). */
  String sign(String id, long timestamp, byte[] body) {
    return VERSION + Base64.getEncoder().encodeToString(hmac(id, timestamp, body));
  }

  /**
   * Checks a received message.
   *
   * @param signatures the {@code webhook-signature} header: one or more {@code v1,<base64>}
   *     separated by spaces (a sender rotating its secret signs with both)
   * @throws IllegalArgumentException with the reason, when it does not check out
   */
  void verify(
      String id,
      String timestamp,
      byte[] body,
      String signatures,
      Instant now,
      Duration tolerance) {
    long seconds;
    try {
      seconds = Long.parseLong(timestamp.strip());
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("webhook-timestamp is not a number");
    }
    // A captured request replayed later is refused: the timestamp is signed too.
    if (Duration.between(Instant.ofEpochSecond(seconds), now).abs().compareTo(tolerance) > 0) {
      throw new IllegalArgumentException("webhook-timestamp is too far from now");
    }
    byte[] expected = hmac(id, seconds, body);
    for (String candidate : signatures.strip().split(" +")) {
      if (!candidate.startsWith(VERSION)) {
        continue; // another scheme (v1a = asymmetric) or garbage
      }
      byte[] given;
      try {
        given = Base64.getDecoder().decode(candidate.substring(VERSION.length()));
      } catch (IllegalArgumentException e) {
        continue;
      }
      if (MessageDigest.isEqual(expected, given)) { // constant time
        return;
      }
    }
    throw new IllegalArgumentException("No matching signature");
  }

  private byte[] hmac(String id, long timestamp, byte[] body) {
    byte[] prefix = (id + "." + timestamp + ".").getBytes(StandardCharsets.UTF_8);
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(key, "HmacSHA256"));
      return mac.doFinal(
          ByteBuffer.allocate(prefix.length + body.length).put(prefix).put(body).array());
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("HmacSHA256 is always available", e);
    }
  }
}
