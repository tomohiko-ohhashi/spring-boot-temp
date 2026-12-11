package com.example.app.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class PushIntegrationTest {

  private static final String PASSWORD = "correct-horse-battery";
  private static final Duration WAIT = Duration.ofSeconds(15);
  private static final FakePushService PUSH_SERVICE = new FakePushService();
  private static final JsonMapper JSON = JsonMapper.builder().build();

  @Value("${local.server.port}")
  int port;

  @Autowired JdbcTemplate jdbc;

  @AfterAll
  static void stopPushService() {
    PUSH_SERVICE.close();
  }

  @Test
  void onlyLoggedInUsersGetTheKey() {
    assertThat(new ApiClient(port).get(ApiPaths.PUSH_KEY).status()).isEqualTo(401);
    String key = register().get(ApiPaths.PUSH_KEY).json().get("publicKey").asString();
    assertThat(VapidKeys.decode(key)).hasSize(65);
  }

  /** The whole trip: VAPID-signed request, encrypted body the browser can read. */
  @Test
  void aTestPushReachesTheBrowser() throws Exception {
    ApiClient client = register();
    Browser browser = new Browser();
    browser.subscribe(client);

    assertThat(client.post(ApiPaths.PUSH_TEST, Map.of()).json().get("devices").asInt())
        .isEqualTo(1);

    FakePushService.Received request = browser.awaitPush();
    assertThat(request.header("TTL")).isEqualTo("86400");
    assertThat(request.header("Content-Encoding")).isEqualTo("aes128gcm");
    assertThat(request.header("Urgency")).isEqualTo("normal");

    // Authorization: vapid t=<JWT signed with the server key>, k=<that key>
    String serverKey = client.get(ApiPaths.PUSH_KEY).json().get("publicKey").asString();
    String authorization = request.header("Authorization");
    assertThat(authorization).startsWith("vapid t=").endsWith(", k=" + serverKey);
    String token = authorization.substring("vapid t=".length(), authorization.indexOf(','));
    String[] parts = token.split("\\.");
    Signature verifier = Signature.getInstance("SHA256withECDSAinP1363Format");
    verifier.initVerify(VapidKeys.publicKey(serverKey));
    verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
    assertThat(verifier.verify(VapidKeys.decode(parts[2]))).isTrue();
    JsonNode claims = JSON.readTree(VapidKeys.decode(parts[1]));
    assertThat(claims.get("aud").asString()).isEqualTo(browser.endpoint.replaceAll("/push/.*", ""));
    assertThat(claims.get("sub").asString()).startsWith("mailto:");
    assertThat(claims.get("exp").asLong()).isGreaterThan(System.currentTimeMillis() / 1000);

    JsonNode message = browser.read(request);
    assertThat(message.get("title").asString()).isEqualTo("Test notification");
    assertThat(message.get("url").asString()).isEqualTo("/account");
  }

  @Test
  void aNotificationIsPushedToo() {
    ApiClient client = register();
    Browser browser = new Browser();
    browser.subscribe(client);

    client.put(
        ApiPaths.ACCOUNT_PASSWORD,
        Map.of("currentPassword", PASSWORD, "newPassword", "a-brand-new-password"));

    JsonNode message = browser.read(browser.awaitPush());
    assertThat(message.get("title").asString()).isEqualTo("Your password was changed");
    assertThat(message.get("url").asString()).isEqualTo("/account");
  }

  @Test
  void anAdminNoticeIsPushedToEveryone() {
    Browser browser = new Browser();
    browser.subscribe(register());
    ApiClient admin = new ApiClient(port);
    admin.login("admin@example.com", "admin-password");

    admin.post(
        ApiPaths.ADMIN_NOTICES, Map.of("title", "Maintenance tonight", "body", "22:00 to 23:00"));

    JsonNode message = browser.read(browser.awaitPush());
    assertThat(message.get("title").asString()).isEqualTo("Maintenance tonight");
    assertThat(message.get("url").asString()).isEqualTo("/notifications"); // no link given
  }

  @Test
  void aSubscriptionThePushServiceNoLongerKnowsIsForgotten() {
    ApiClient client = register();
    Browser browser = new Browser();
    browser.subscribe(client);
    PUSH_SERVICE.answer(browser.endpoint, 410);

    client.post(ApiPaths.PUSH_TEST, Map.of());

    await().atMost(WAIT).until(() -> rows(browser.endpoint) == 0);
  }

  @Test
  void aBusyPushServiceIsTriedAgainLater() {
    ApiClient client = register();
    Browser browser = new Browser();
    browser.subscribe(client);
    PUSH_SERVICE.answer(browser.endpoint, 503);

    client.post(ApiPaths.PUSH_TEST, Map.of());

    await().atMost(WAIT).until(() -> attemptsFor(browser) == 1);
    assertThat(rows(browser.endpoint)).isEqualTo(1);
    jdbc.update("DELETE FROM task_queue WHERE payload ->> 'subscriptionId' = ?", browser.id());
  }

  /** The endpoint comes from the browser: the server must not post to any address it is given. */
  @Test
  void onlyPushServicesAndRealKeysAreAccepted() {
    ApiClient client = register();
    Browser browser = new Browser();
    for (String endpoint :
        List.of(
            "https://evil.example/push/1",
            "http://169.254.169.254/latest/meta-data",
            "http://user@localhost/push/1",
            "ftp://localhost/push/1",
            "not a url")) {
      var response = client.put(ApiPaths.PUSH_SUBSCRIPTION, browser.body(endpoint));
      assertThat(response.status()).as(endpoint).isEqualTo(400);
      assertThat(response.json().get("errors").has("endpoint")).as(endpoint).isTrue();
    }

    Map<String, String> offCurve = new java.util.HashMap<>(browser.body(browser.endpoint));
    byte[] point = VapidKeys.decode(offCurve.get("p256dh"));
    point[64] ^= 1;
    offCurve.put("p256dh", VapidKeys.base64Url(point));
    assertThat(client.put(ApiPaths.PUSH_SUBSCRIPTION, offCurve).json().get("errors").has("p256dh"))
        .isTrue();

    Map<String, String> shortAuth = new java.util.HashMap<>(browser.body(browser.endpoint));
    shortAuth.put("auth", "AAAA");
    assertThat(client.put(ApiPaths.PUSH_SUBSCRIPTION, shortAuth).json().get("errors").has("auth"))
        .isTrue();
    assertThat(rows(browser.endpoint)).isZero();
  }

  @Test
  void loggingADeviceOutStopsItsPushes() {
    String email = "push-" + UUID.randomUUID() + "@example.com";
    ApiClient laptop = register(email);
    ApiClient phone = new ApiClient(port);
    phone.login(email, PASSWORD);
    Browser phoneBrowser = new Browser();
    phoneBrowser.subscribe(phone);
    Browser laptopBrowser = new Browser();
    laptopBrowser.subscribe(laptop);

    // A password change logs out every other device.
    laptop.put(
        ApiPaths.ACCOUNT_PASSWORD,
        Map.of("currentPassword", PASSWORD, "newPassword", "a-brand-new-password"));
    assertThat(rows(phoneBrowser.endpoint)).isZero();
    assertThat(rows(laptopBrowser.endpoint)).isEqualTo(1);

    laptop.post(ApiPaths.AUTH_LOGOUT, Map.of());
    assertThat(rows(laptopBrowser.endpoint)).isZero();
  }

  @Test
  void aBrowserBelongsToWhoeverSavedItLast() {
    ApiClient first = register();
    ApiClient second = register();
    Browser shared = new Browser();
    shared.subscribe(first);
    shared.subscribe(second);
    assertThat(rows(shared.endpoint)).isEqualTo(1);

    // The first user cannot remove it any more; the second can.
    assertThat(first.post(ApiPaths.PUSH_UNSUBSCRIBE, Map.of("endpoint", shared.endpoint)).status())
        .isEqualTo(204);
    assertThat(rows(shared.endpoint)).isEqualTo(1);
    second.post(ApiPaths.PUSH_UNSUBSCRIBE, Map.of("endpoint", shared.endpoint));
    assertThat(rows(shared.endpoint)).isZero();
  }

  private ApiClient register() {
    return register("push-" + UUID.randomUUID() + "@example.com");
  }

  private ApiClient register(String email) {
    ApiClient client = new ApiClient(port);
    var response =
        client.post(
            ApiPaths.AUTH_REGISTER,
            Map.of(
                "email",
                email,
                "password",
                PASSWORD,
                "displayName",
                "Push Test",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }

  private int rows(String endpoint) {
    Integer count =
        jdbc.queryForObject(
            "SELECT count(*) FROM push_subscriptions WHERE endpoint = ?", Integer.class, endpoint);
    return count == null ? 0 : count;
  }

  private int attemptsFor(Browser browser) {
    List<Integer> attempts =
        jdbc.queryForList(
            "SELECT attempts FROM task_queue WHERE type = 'push.send'"
                + " AND payload ->> 'subscriptionId' = ?",
            Integer.class,
            browser.id());
    return attempts.isEmpty() ? 0 : attempts.getFirst();
  }

  /** A browser profile: its own key pair and secret, and an endpoint at the fake push service. */
  private final class Browser {

    final KeyPair keys = VapidKeys.generate();
    final byte[] auth = new byte[16];
    final String endpoint = PUSH_SERVICE.newEndpoint();

    Browser() {
      new SecureRandom().nextBytes(auth);
    }

    Map<String, String> body(String endpoint) {
      return Map.of(
          "endpoint",
          endpoint,
          "p256dh",
          VapidKeys.base64Url(VapidKeys.encode((ECPublicKey) keys.getPublic())),
          "auth",
          VapidKeys.base64Url(auth));
    }

    void subscribe(ApiClient client) {
      assertThat(client.put(ApiPaths.PUSH_SUBSCRIPTION, body(endpoint)).status()).isEqualTo(204);
    }

    String id() {
      return jdbc.queryForObject(
          "SELECT id::text FROM push_subscriptions WHERE endpoint = ?", String.class, endpoint);
    }

    FakePushService.Received awaitPush() {
      await().atMost(WAIT).until(() -> !PUSH_SERVICE.receivedAt(endpoint).isEmpty());
      return PUSH_SERVICE.receivedAt(endpoint).getFirst();
    }

    JsonNode read(FakePushService.Received request) {
      return JSON.readTree(PushTestBrowser.decrypt(request.body(), keys, auth));
    }
  }
}
