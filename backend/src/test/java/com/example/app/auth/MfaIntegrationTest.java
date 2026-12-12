package com.example.app.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import com.example.app.support.Mailbox;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

@IntegrationTest
class MfaIntegrationTest {

  private static final String PASSWORD = "correct-horse-battery";
  private static final Map<String, String> CONFIRM = Map.of("currentPassword", PASSWORD);

  @Value("${local.server.port}")
  int port;

  @Autowired Mailbox mailbox;

  @Autowired JdbcTemplate jdbc;

  @Test
  void loginAsksForACodeOnlyAfterTheSetupIsFinished() {
    String email = newEmail();
    ApiClient client = register(email);

    assertThat(client.post(ApiPaths.ACCOUNT_MFA_SETUP, Map.of("currentPassword", "wrong")).status())
        .isEqualTo(400);
    var setup = client.post(ApiPaths.ACCOUNT_MFA_SETUP, CONFIRM);
    assertThat(setup.status()).isEqualTo(200);
    assertThat(setup.json().get("otpauthUri").asString())
        .startsWith("otpauth://totp/App:")
        .contains("secret=" + setup.json().get("secret").asString());
    byte[] secret = base32(setup.json().get("secret").asString());

    // Not on yet: the password alone still logs in.
    assertThat(new ApiClient(port).login(email, PASSWORD).status()).isEqualTo(200);

    var wrong = client.post(ApiPaths.ACCOUNT_MFA_ENABLE, Map.of("code", "000000"));
    assertThat(wrong.status()).isEqualTo(400);
    assertThat(wrong.json().at("/errors/code").asString()).isEqualTo("The code is not correct.");

    var enabled = client.post(ApiPaths.ACCOUNT_MFA_ENABLE, Map.of("code", code(secret, 0)));
    assertThat(enabled.status()).isEqualTo(200);
    assertThat(enabled.json().get("codes").size()).isEqualTo(10);
    assertThat(mailbox.latestTo(email).subject()).isEqualTo("Two-factor authentication is on");

    var status = client.get(ApiPaths.ACCOUNT_MFA).json();
    assertThat(status.get("enabled").asBoolean()).isTrue();
    assertThat(status.get("backupCodesLeft").asInt()).isEqualTo(10);

    ApiClient browser = new ApiClient(port);
    var asked = browser.login(email, PASSWORD);
    assertThat(asked.status()).isEqualTo(401);
    assertThat(asked.json().get("type").asString()).isEqualTo("urn:problem-type:mfa-required");
    assertThat(browser.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);

    // The code used to finish the setup does not work again; the next one does, once.
    assertThat(login(browser, email, code(secret, 0)).status()).isEqualTo(400);
    String next = code(secret, 1);
    assertThat(login(browser, email, next.substring(0, 3) + " " + next.substring(3)).status())
        .isEqualTo(200);
    assertThat(browser.get(ApiPaths.AUTH_ME).status()).isEqualTo(200);
    assertThat(login(new ApiClient(port), email, next).status()).isEqualTo(400);
  }

  @Test
  void eachBackupCodeWorksOnce() {
    String email = newEmail();
    ApiClient client = register(email);
    List<String> codes = turnOn(client);

    assertThat(login(new ApiClient(port), email, codes.getFirst().toUpperCase()).status())
        .isEqualTo(200);
    assertThat(login(new ApiClient(port), email, codes.getFirst()).status()).isEqualTo(400);
    assertThat(client.get(ApiPaths.ACCOUNT_MFA).json().get("backupCodesLeft").asInt()).isEqualTo(9);

    var renewed = client.post(ApiPaths.ACCOUNT_MFA_BACKUP_CODES, CONFIRM);
    assertThat(renewed.status()).isEqualTo(200);
    assertThat(login(new ApiClient(port), email, codes.get(1)).status()).isEqualTo(400);
    String fresh = renewed.json().get("codes").get(0).asString();
    assertThat(login(new ApiClient(port), email, fresh).status()).isEqualTo(200);
  }

  @Test
  void wrongCodesCountTowardsTheLockout() {
    String email = newEmail();
    turnOn(register(email));
    ApiClient attacker = new ApiClient(port, "203.0.113.77");
    for (int i = 0; i < 5; i++) {
      assertThat(login(attacker, email, "999999").status()).isEqualTo(400);
    }
    assertThat(login(attacker, email, "999999").status()).isEqualTo(429);
  }

  @Test
  void turningItOffNeedsThePassword() {
    String email = newEmail();
    ApiClient client = register(email);
    turnOn(client);

    assertThat(
            client.post(ApiPaths.ACCOUNT_MFA_DISABLE, Map.of("currentPassword", "wrong")).status())
        .isEqualTo(400);
    assertThat(client.post(ApiPaths.ACCOUNT_MFA_DISABLE, CONFIRM).status()).isEqualTo(204);
    assertThat(client.post(ApiPaths.ACCOUNT_MFA_DISABLE, CONFIRM).status()).isEqualTo(409);
    assertThat(new ApiClient(port).login(email, PASSWORD).status()).isEqualTo(200);
    assertThat(mailbox.latestTo(email).subject())
        .isEqualTo("Two-factor authentication was turned off");
  }

  @Test
  void anAdminCanTurnItOffForAUserWhoLostTheirPhone() {
    String email = newEmail();
    ApiClient user = register(email);
    turnOn(user);
    String id = user.get(ApiPaths.AUTH_ME).json().get("id").asString();

    ApiClient admin = new ApiClient(port);
    assertThat(admin.login("admin@example.com", "admin-password").status()).isEqualTo(200);
    String path = ApiPaths.ADMIN_USER_MFA.replace("{id}", id);
    assertThat(
            admin.get(ApiPaths.ADMIN_USER.replace("{id}", id)).json().get("mfaEnabled").asBoolean())
        .isTrue();

    assertThat(admin.delete(path).status()).isEqualTo(204);
    assertThat(admin.delete(path).status()).isEqualTo(409);
    assertThat(user.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
    assertThat(new ApiClient(port).login(email, PASSWORD).status()).isEqualTo(200);
  }

  @Test
  void theSecretIsStoredEncrypted() {
    ApiClient client = register(newEmail());
    var setup = client.post(ApiPaths.ACCOUNT_MFA_SETUP, CONFIRM).json();
    String id = client.get(ApiPaths.AUTH_ME).json().get("id").asString();
    byte[] stored =
        jdbc.queryForObject(
            "SELECT secret FROM user_totp WHERE user_id = ?", byte[].class, UUID.fromString(id));
    byte[] secret = base32(setup.get("secret").asString());
    assertThat(stored).hasSize(12 + secret.length + 16);
    assertThat(new String(stored, java.nio.charset.StandardCharsets.ISO_8859_1))
        .doesNotContain(new String(secret, java.nio.charset.StandardCharsets.ISO_8859_1));
  }

  private List<String> turnOn(ApiClient client) {
    byte[] secret =
        base32(client.post(ApiPaths.ACCOUNT_MFA_SETUP, CONFIRM).json().get("secret").asString());
    JsonNode codes =
        client
            .post(ApiPaths.ACCOUNT_MFA_ENABLE, Map.of("code", code(secret, 0)))
            .json()
            .get("codes");
    List<String> list = new ArrayList<>();
    codes.forEach(code -> list.add(code.asString()));
    return list;
  }

  private static ApiClient.Response login(ApiClient client, String email, String code) {
    Map<String, String> body = new HashMap<>();
    body.put("email", email);
    body.put("password", PASSWORD);
    body.put("code", code);
    return client.post(ApiPaths.AUTH_LOGIN, body);
  }

  /** The app's code {@code offset} steps from now. */
  private static String code(byte[] secret, int offset) {
    return Totp.code(secret, Totp.step(Instant.now()) + offset);
  }

  private static byte[] base32(String text) {
    String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    int buffer = 0;
    int bits = 0;
    for (char c : text.toCharArray()) {
      buffer = (buffer << 5) | alphabet.indexOf(c);
      bits += 5;
      if (bits >= 8) {
        out.write((buffer >> (bits - 8)) & 0xff);
        bits -= 8;
      }
    }
    return out.toByteArray();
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
                "Mfa Test",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }

  private static String newEmail() {
    return "mfa-" + UUID.randomUUID() + "@example.com";
  }
}
