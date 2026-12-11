package com.example.app.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

@IntegrationTest
class AuthIntegrationTest {

  @Value("${local.server.port}")
  int port;

  ApiClient client;

  @BeforeEach
  void setUp() {
    client = new ApiClient(port);
  }

  @Test
  void seededUserCanLogInAndOut() {
    var login = client.login("user@example.com", "user-password");
    assertThat(login.status()).isEqualTo(200);
    assertThat(login.json().get("role").asString()).isEqualTo("USER");
    assertThat(login.body()).doesNotContain("password");

    assertThat(client.get("/api/auth/me").json().get("email").asString())
        .isEqualTo("user@example.com");

    assertThat(client.post("/api/auth/logout", null).status()).isEqualTo(204);
    assertThat(client.get("/api/auth/me").status()).isEqualTo(401);
  }

  @Test
  void loginChangesTheSessionId() {
    client.login("user@example.com", "user-password");
    String before = client.cookie("SESSION");
    String csrfBefore = client.cookie("XSRF-TOKEN");
    assertThat(before).isNotNull();

    assertThat(client.login("admin@example.com", "admin-password").status()).isEqualTo(200);
    assertThat(client.cookie("SESSION")).isNotNull().isNotEqualTo(before);
    assertThat(client.cookie("XSRF-TOKEN")).isNotNull().isNotEqualTo(csrfBefore);
  }

  @Test
  void registerCreatesAUserAndLogsIn() {
    String email = "new-" + UUID.randomUUID() + "@example.com";
    var response =
        client.post(
            "/api/auth/register",
            Map.of("email", email, "password", "correct-horse-battery", "displayName", "New"));
    assertThat(response.status()).isEqualTo(201);
    assertThat(client.get("/api/auth/me").json().get("email").asString()).isEqualTo(email);

    var duplicate =
        new ApiClient(port)
            .post(
                "/api/auth/register",
                Map.of(
                    "email", email.toUpperCase(),
                    "password", "correct-horse-battery",
                    "displayName", "Dup"));
    assertThat(duplicate.status()).isEqualTo(409);
  }

  @Test
  void registerRejectsWeakPasswords() {
    var response =
        client.post(
            "/api/auth/register",
            Map.of("email", "weak@example.com", "password", "short", "displayName", "Weak"));
    assertThat(response.status()).isEqualTo(400);
    assertThat(response.json().get("errors").has("password")).isTrue();
  }

  @Test
  void writesWithoutCsrfTokenAreRejected() {
    var response =
        client.postWithoutCsrf(
            "/api/auth/login", new ApiClient.Credentials("user@example.com", "user-password"));
    assertThat(response.status()).isEqualTo(403);
  }

  @Test
  void wrongPasswordAndUnknownUserLookTheSame() {
    var wrongPassword = client.login("user@example.com", "nope-nope-nope");
    var unknownUser = client.login("nobody@example.com", "nope-nope-nope");
    assertThat(wrongPassword.status()).isEqualTo(401);
    assertThat(unknownUser.status()).isEqualTo(401);
    assertThat(wrongPassword.json().get("detail")).isEqualTo(unknownUser.json().get("detail"));
  }

  @Test
  void accountLocksAfterRepeatedFailures() {
    String email = "lock-" + UUID.randomUUID() + "@example.com";
    client.post(
        "/api/auth/register",
        Map.of("email", email, "password", "correct-horse-battery", "displayName", "Lock"));

    ApiClient attacker = new ApiClient(port);
    for (int i = 0; i < 5; i++) {
      assertThat(attacker.login(email, "wrong-password-" + i).status()).isEqualTo(401);
    }
    assertThat(attacker.login(email, "correct-horse-battery").status()).isEqualTo(429);
  }

  @Test
  void protectedEndpointsNeedLogin() {
    assertThat(client.get("/api/notes").status()).isEqualTo(401);
  }

  @Test
  void adminEndpointNeedsAdminRole() {
    client.login("user@example.com", "user-password");
    assertThat(client.get("/api/admin/users").status()).isEqualTo(403);

    ApiClient admin = new ApiClient(port);
    admin.login("admin@example.com", "admin-password");
    var users = admin.get("/api/admin/users");
    assertThat(users.status()).isEqualTo(200);
    assertThat(users.json().get("content").size()).isGreaterThanOrEqualTo(2);
  }

  @Test
  void apiResponsesCarrySecurityHeaders() {
    var response = client.get("/api/auth/csrf");
    assertThat(response.headers().getFirst("Content-Security-Policy"))
        .isEqualTo("default-src 'none'; frame-ancestors 'none'");
    assertThat(response.headers().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
    assertThat(response.headers().getFirst("X-Frame-Options")).isEqualTo("DENY");
  }
}
