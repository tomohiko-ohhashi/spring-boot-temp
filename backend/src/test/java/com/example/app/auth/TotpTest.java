package com.example.app.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class TotpTest {

  /** The SHA-1 secret from the test vectors in RFC 6238, appendix B. */
  private static final byte[] SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

  @Test
  void codesMatchTheRfcTestVectors() {
    // RFC 6238 lists 8-digit codes; authenticator apps show the last 6.
    assertThat(Totp.code(SECRET, Totp.step(Instant.ofEpochSecond(59)))).isEqualTo("287082");
    assertThat(Totp.code(SECRET, Totp.step(Instant.ofEpochSecond(1111111109)))).isEqualTo("081804");
    assertThat(Totp.code(SECRET, Totp.step(Instant.ofEpochSecond(1234567890)))).isEqualTo("005924");
    assertThat(Totp.code(SECRET, Totp.step(Instant.ofEpochSecond(20000000000L))))
        .isEqualTo("353130");
  }

  @Test
  void theCodeBeforeAndAfterIsAcceptedButNotOlderOnes() {
    Instant now = Instant.ofEpochSecond(1234567890);
    long step = Totp.step(now);
    assertThat(Totp.verify(SECRET, Totp.code(SECRET, step - 1), now)).hasValue(step - 1);
    assertThat(Totp.verify(SECRET, Totp.code(SECRET, step + 1), now)).hasValue(step + 1);
    assertThat(Totp.verify(SECRET, Totp.code(SECRET, step - 2), now)).isEmpty();
    assertThat(Totp.verify(SECRET, "12345", now)).isEmpty();
    assertThat(Totp.verify(SECRET, "abcdef", now)).isEmpty();
  }

  @Test
  void secretsAreBase32ForAuthenticatorApps() {
    assertThat(Totp.base32(SECRET)).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
    assertThat(Totp.base32(new byte[] {(byte) 0xff})).isEqualTo("74");
  }

  @Test
  void theUriNamesTheIssuerAndAccount() {
    assertThat(Totp.uri("My App", "a+b@example.com", SECRET))
        .isEqualTo(
            "otpauth://totp/My%20App:a%2Bb%40example.com"
                + "?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&issuer=My%20App"
                + "&algorithm=SHA1&digits=6&period=30");
  }
}
