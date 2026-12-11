package com.example.app.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.app.common.ApiPaths;
import com.example.app.common.TooManyRequestsException;
import com.example.app.ratelimit.RateLimitProperties.By;
import com.example.app.ratelimit.RateLimitProperties.Policy;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;

/** Limits are off for the other tests (see IntegrationTest); on here, against the real Valkey. */
@IntegrationTest
class RateLimitIntegrationTest {

  @Value("${local.server.port}")
  int port;

  @Autowired RateLimiter limiter;
  @Autowired StringRedisTemplate redis;

  @BeforeEach
  void turnOn() {
    limiter.setEnabled(true);
  }

  @AfterEach
  void turnOff() {
    limiter.setEnabled(false);
  }

  @Test
  void callsComeAtOnceUpToTheLimitThenOneEveryInterval() throws InterruptedException {
    RateLimiter tiny =
        new RateLimiter(
            redis,
            new RateLimitProperties(
                true, Map.of("tiny", new Policy(3, Duration.ofMillis(600), By.IP))));
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRemoteAddr(uniqueIp());

    for (int i = 0; i < 3; i++) {
      tiny.check("tiny", request);
    }
    assertThatThrownBy(() -> tiny.check("tiny", request))
        .isInstanceOfSatisfying(
            TooManyRequestsException.class,
            e -> assertThat(e.retryAfter()).isBetween(Duration.ZERO, Duration.ofMillis(200)));

    Thread.sleep(250); // one interval (600 ms / 3) later, one more call is allowed
    tiny.check("tiny", request);
    assertThatThrownBy(() -> tiny.check("tiny", request))
        .isInstanceOf(TooManyRequestsException.class);
  }

  @Test
  void signUpIsLimitedPerClientIp() {
    ApiClient client = new ApiClient(port, uniqueIp());
    for (int i = 0; i < 20; i++) {
      // Invalid on purpose: a refused sign-up counts too, and no users pile up.
      assertThat(client.post(ApiPaths.AUTH_REGISTER, Map.of()).status()).isEqualTo(400);
    }

    ApiClient.Response refused = client.post(ApiPaths.AUTH_REGISTER, Map.of());
    assertThat(refused.status()).isEqualTo(429);
    assertThat(refused.headers().getContentType()).hasToString("application/problem+json");
    assertThat(refused.json().get("type").asString())
        .isEqualTo("urn:problem-type:too-many-requests");
    // 1 hour / 20 = one more every 3 minutes.
    long retryAfter =
        Long.parseLong(Objects.requireNonNull(refused.headers().getFirst("Retry-After")));
    assertThat(retryAfter).isBetween(170L, 180L);
    assertThat(refused.json().get("retryAfter").asLong()).isEqualTo(retryAfter);
    assertThat(refused.json().get("detail").asString())
        .isEqualTo("Too many requests. Try again in 3 minutes.");

    // Someone else is not affected.
    assertThat(new ApiClient(port, uniqueIp()).post(ApiPaths.AUTH_REGISTER, Map.of()).status())
        .isEqualTo(400);
  }

  @Test
  void loggedInUsersAreCountedEachOnTheirOwn() {
    String sharedIp = uniqueIp(); // e.g. one office behind one address
    ApiClient user = loggedIn(sharedIp, "user@example.com", "user-password");
    ApiClient support = loggedIn(sharedIp, "support@example.com", "support-password");

    for (int i = 0; i < 10; i++) {
      assertThat(user.post(ApiPaths.PUSH_TEST, null).status()).isEqualTo(200);
    }
    assertThat(user.post(ApiPaths.PUSH_TEST, null).status()).isEqualTo(429);
    assertThat(support.post(ApiPaths.PUSH_TEST, null).status()).isEqualTo(200);

    // Clean up, so a later run of this test starts with a fresh allowance.
    redis.delete(redis.keys("rate:push-test:*"));
  }

  @Test
  void theWaitIsSaidInWordsRoundedUp() {
    assertThat(RateLimiter.inWords(Duration.ofMillis(200))).isEqualTo("1 second");
    assertThat(RateLimiter.inWords(Duration.ofSeconds(59))).isEqualTo("59 seconds");
    assertThat(RateLimiter.inWords(Duration.ofSeconds(61))).isEqualTo("2 minutes");
    assertThat(RateLimiter.inWords(Duration.ofMinutes(60))).isEqualTo("1 hour");
    assertThat(RateLimiter.inWords(Duration.ofMinutes(61))).isEqualTo("2 hours");
  }

  @Test
  void offMeansOff() {
    limiter.setEnabled(false);
    ApiClient client = new ApiClient(port, uniqueIp());
    for (int i = 0; i < 25; i++) {
      assertThat(client.post(ApiPaths.AUTH_REGISTER, Map.of()).status()).isEqualTo(400);
    }
  }

  private ApiClient loggedIn(String ip, String email, String password) {
    ApiClient client = new ApiClient(port, ip);
    assertThat(client.login(email, password).status()).isEqualTo(200);
    return client;
  }

  /** A made-up client address (from 10.0.0.0/8), new for each client, so tests do not collide. */
  private static String uniqueIp() {
    int n = UUID.randomUUID().hashCode() & 0xffffff;
    return "10." + (n >> 16) + "." + ((n >> 8) & 0xff) + "." + (n & 0xff);
  }
}
