package com.example.app.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;

@IntegrationTest
class DeviceSessionsIntegrationTest {

  private static final String PASSWORD = "correct-horse-battery";

  @Value("${local.server.port}")
  int port;

  @Test
  void listsEveryDeviceAndMarksThisOne() {
    String email = newEmail();
    ApiClient laptop = register(email);
    new ApiClient(port, "203.0.113.7").login(email, PASSWORD);

    JsonNode sessions = laptop.get(ApiPaths.ACCOUNT_SESSIONS).json();
    assertThat(sessions).hasSize(2);
    assertThat(stream(sessions).filter(s -> s.get("current").asBoolean())).hasSize(1);
    assertThat(stream(sessions).map(s -> s.get("ipAddress").asString())).contains("203.0.113.7");
    // Never the session id (the cookie value) itself.
    assertThat(sessions.toString()).doesNotContain(laptop.cookie("SESSION"));
  }

  @Test
  void endsAnotherDeviceButNotThisOne() {
    String email = newEmail();
    ApiClient laptop = register(email);
    ApiClient phone = new ApiClient(port);
    phone.login(email, PASSWORD);

    JsonNode sessions = laptop.get(ApiPaths.ACCOUNT_SESSIONS).json();
    String phoneId = idOf(sessions, false);
    String laptopId = idOf(sessions, true);

    assertThat(laptop.delete(ApiPaths.ACCOUNT_SESSIONS + "/" + laptopId).status()).isEqualTo(404);
    assertThat(laptop.delete(ApiPaths.ACCOUNT_SESSIONS + "/" + phoneId).status()).isEqualTo(204);
    assertThat(phone.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
    assertThat(laptop.get(ApiPaths.AUTH_ME).status()).isEqualTo(200);
  }

  @Test
  void endsEveryOtherDeviceAtOnce() {
    String email = newEmail();
    ApiClient laptop = register(email);
    ApiClient phone = new ApiClient(port);
    phone.login(email, PASSWORD);
    ApiClient tablet = new ApiClient(port);
    tablet.login(email, PASSWORD);

    assertThat(laptop.delete(ApiPaths.ACCOUNT_SESSIONS).status()).isEqualTo(204);
    assertThat(phone.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
    assertThat(tablet.get(ApiPaths.AUTH_ME).status()).isEqualTo(401);
    assertThat(laptop.get(ApiPaths.ACCOUNT_SESSIONS).json()).hasSize(1);
  }

  @Test
  void anotherUsersSessionCannotBeEnded() {
    String email = newEmail();
    ApiClient victim = register(email);
    String victimId = idOf(victim.get(ApiPaths.ACCOUNT_SESSIONS).json(), true);

    ApiClient stranger = register(newEmail());
    assertThat(stranger.delete(ApiPaths.ACCOUNT_SESSIONS + "/" + victimId).status()).isEqualTo(404);
    assertThat(victim.get(ApiPaths.AUTH_ME).status()).isEqualTo(200);
  }

  private static String idOf(JsonNode sessions, boolean current) {
    return stream(sessions)
        .filter(s -> s.get("current").asBoolean() == current)
        .findFirst()
        .orElseThrow()
        .get("id")
        .asString();
  }

  private static Stream<JsonNode> stream(JsonNode array) {
    return StreamSupport.stream(array.spliterator(), false);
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
                "Device Test",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }

  private static String newEmail() {
    return "device-" + UUID.randomUUID() + "@example.com";
  }
}
