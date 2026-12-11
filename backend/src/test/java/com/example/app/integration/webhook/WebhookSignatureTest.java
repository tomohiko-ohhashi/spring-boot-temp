package com.example.app.integration.webhook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class WebhookSignatureTest {

  // The example of the Standard Webhooks spec and its reference libraries.
  private static final String SECRET = "whsec_MfKQ9r8GKYqrTwjUPD8ILPZIo2LaLaSw";
  private static final String ID = "msg_p5jXN8AQM9LWM0D4loKWxJek";
  private static final long TIMESTAMP = 1614265330;
  private static final byte[] BODY = "{\"test\": 2432232314}".getBytes(StandardCharsets.UTF_8);
  private static final String SIGNATURE = "v1,g0hM9SsE+OTPJTGt/tmIKtSyZlE3uFJELVlNIOLJ1OE=";
  private static final Instant THEN = Instant.ofEpochSecond(TIMESTAMP);
  private static final Duration TOLERANCE = Duration.ofMinutes(5);

  private final WebhookSignature signature = new WebhookSignature(SECRET);

  @Test
  void matchesTheSpecExample() {
    assertThat(signature.sign(ID, TIMESTAMP, BODY)).isEqualTo(SIGNATURE);
    assertThatCode(() -> verify(BODY, SIGNATURE, THEN)).doesNotThrowAnyException();
  }

  @Test
  void anyOfSeveralSignaturesWillDo() {
    String header = "v1a,abc v1,AAAA " + SIGNATURE;
    assertThatCode(() -> verify(BODY, header, THEN)).doesNotThrowAnyException();
  }

  @Test
  void aChangedBodyOrIdFails() {
    byte[] changed = "{\"test\": 2432232315}".getBytes(StandardCharsets.UTF_8);
    assertThatThrownBy(() -> verify(changed, SIGNATURE, THEN))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            signature.verify(
                "msg_other", Long.toString(TIMESTAMP), BODY, SIGNATURE, THEN, TOLERANCE))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void anOldOrFutureTimestampFails() {
    assertThatCode(() -> verify(BODY, SIGNATURE, THEN.plus(Duration.ofMinutes(4))))
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> verify(BODY, SIGNATURE, THEN.plus(Duration.ofMinutes(6))))
        .hasMessageContaining("timestamp");
    assertThatThrownBy(() -> verify(BODY, SIGNATURE, THEN.minus(Duration.ofMinutes(6))))
        .hasMessageContaining("timestamp");
  }

  @Test
  void aShortSecretIsRefused() {
    assertThatThrownBy(() -> new WebhookSignature("short"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private void verify(byte[] body, String header, Instant now) {
    signature.verify(ID, Long.toString(TIMESTAMP), body, header, now, TOLERANCE);
  }
}
