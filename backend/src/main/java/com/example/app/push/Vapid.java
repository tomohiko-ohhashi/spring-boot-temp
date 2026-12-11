package com.example.app.push;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * VAPID (RFC 8292): the server signs a short JWT with its key pair for each push service, so the
 * service knows which server a request comes from and that it matches the key the browser
 * subscribed with.
 */
final class Vapid {

  /** Push services accept tokens valid for at most 24 hours. */
  private static final Duration VALIDITY = Duration.ofHours(12);

  private static final String HEADER =
      VapidKeys.base64Url(
          "{\"typ\":\"JWT\",\"alg\":\"ES256\"}".getBytes(StandardCharsets.US_ASCII));

  private Vapid() {}

  /**
   * The {@code Authorization} header value for a request to {@code endpoint}.
   *
   * @param subject a {@code mailto:} or {@code https:} contact for the push service
   */
  static String authorization(
      URI endpoint,
      ECPublicKey publicKey,
      ECPrivateKey privateKey,
      String subject,
      Instant now,
      JsonMapper json) {
    Map<String, Object> claims = new LinkedHashMap<>();
    claims.put("aud", endpoint.getScheme() + "://" + endpoint.getRawAuthority());
    claims.put("exp", now.plus(VALIDITY).getEpochSecond());
    claims.put("sub", subject);
    String unsigned = HEADER + "." + VapidKeys.base64Url(json.writeValueAsBytes(claims));
    try {
      // ES256 in a JWT is the raw r || s (64 bytes), not the DER the JDK signs by default.
      Signature signer = Signature.getInstance("SHA256withECDSAinP1363Format");
      signer.initSign(privateKey);
      signer.update(unsigned.getBytes(StandardCharsets.US_ASCII));
      String token = unsigned + "." + VapidKeys.base64Url(signer.sign());
      return "vapid t=" + token + ", k=" + VapidKeys.base64Url(VapidKeys.encode(publicKey));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("Cannot sign the VAPID token", e);
    }
  }
}
