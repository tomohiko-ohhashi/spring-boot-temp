package com.example.app.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.support.TestMessages;
import java.time.Duration;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSourceResolvable;

class DurationsTest {

  private final Messages messages = TestMessages.create();

  @Test
  void aWaitIsRoundedUpToTheNextWholeUnit() {
    assertThat(words(Durations.roundedUp(Duration.ofMillis(200)))).isEqualTo("1 second");
    assertThat(words(Durations.roundedUp(Duration.ofSeconds(59)))).isEqualTo("59 seconds");
    assertThat(words(Durations.roundedUp(Duration.ofSeconds(61)))).isEqualTo("2 minutes");
    assertThat(words(Durations.roundedUp(Duration.ofMinutes(60)))).isEqualTo("1 hour");
    assertThat(words(Durations.roundedUp(Duration.ofMinutes(61)))).isEqualTo("2 hours");
  }

  @Test
  void aLengthIsInWholeHoursOrMinutes() {
    assertThat(words(Durations.describe(Duration.ofHours(24)))).isEqualTo("24 hours");
    assertThat(words(Durations.describe(Duration.ofMinutes(90)))).isEqualTo("90 minutes");
    assertThat(words(Durations.describe(Duration.ofSeconds(10)))).isEqualTo("1 minute");
  }

  @Test
  void japaneseHasNoPlural() {
    assertThat(messages.get(Locale.JAPANESE, Durations.describe(Duration.ofHours(1))))
        .isEqualTo("1時間");
    assertThat(
            messages.get(
                Locale.JAPANESE,
                "error.tooManyRequests.retryIn",
                Durations.roundedUp(Duration.ofSeconds(30))))
        .isEqualTo("リクエストが多すぎます。30秒後にもう一度お試しください。");
  }

  private String words(MessageSourceResolvable duration) {
    return messages.get(Locale.ENGLISH, duration);
  }
}
