package com.example.app.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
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
            Map.of(
                "email",
                email,
                "password",
                "correct-horse-battery",
                "displayName",
                "New",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    assertThat(client.get("/api/auth/me").json().get("email").asString()).isEqualTo(email);

    var duplicate =
        new ApiClient(port)
            .post(
                "/api/auth/register",
                Map.of(
                    "email",
                    email.toUpperCase(),
                    "password",
                    "correct-horse-battery",
                    "displayName",
                    "Dup",
                    "acceptTerms",
                    true));
    assertThat(duplicate.status()).isEqualTo(409);
  }

  @Test
  void simultaneousRegistrationsWithTheSameEmailConflictInsteadOfFailing() throws Exception {
    String email = "race-" + UUID.randomUUID() + "@example.com";
    Map<String, Object> body =
        Map.of(
            "email",
            email,
            "password",
            "correct-horse-battery",
            "displayName",
            "Race",
            "acceptTerms",
            true);
    List<ApiClient> clients = IntStream.range(0, 8).mapToObj(i -> new ApiClient(port)).toList();
    clients.forEach(c -> c.get("/api/auth/csrf"));

    List<Integer> statuses;
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      var start = new CountDownLatch(1);
      var futures =
          clients.stream()
              .map(c ->
                  executor.submit(() -> {
                    start.await();
                    return c.post("/api/auth/register", body).status();
                  }))
              .toList();
      start.countDown();
      statuses = new ArrayList<>();
      for (var future : futures) {
        statuses.add(future.get());
      }
    }
    assertThat(statuses).containsOnly(201, 409);
    assertThat(statuses).containsOnlyOnce(201);
  }

  @Test
  void registerRejectsWeakPasswords() {
    var response =
        client.post(
            "/api/auth/register",
            Map.of(
                "email",
                "weak@example.com",
                "password",
                "short",
                "displayName",
                "Weak",
                "acceptTerms",
                true));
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
  void repeatedFailuresLockOutThatClientButNotTheOwner() {
    String email = "lock-" + UUID.randomUUID() + "@example.com";
    client.post(
        "/api/auth/register",
        Map.of(
            "email",
            email,
            "password",
            "correct-horse-battery",
            "displayName",
            "Lock",
            "acceptTerms",
            true));

    ApiClient attacker = new ApiClient(port, "203.0.113.7");
    for (int i = 0; i < 5; i++) {
      assertThat(attacker.login(email, "wrong-password-" + i).status()).isEqualTo(401);
    }
    // Locked even with the right password, so guessing on is pointless...
    assertThat(attacker.login(email, "correct-horse-battery").status()).isEqualTo(429);
    // ...but the owner, on another network, can still log in.
    ApiClient owner = new ApiClient(port, "198.51.100.20");
    assertThat(owner.login(email, "correct-horse-battery").status()).isEqualTo(200);
  }

  @Test
  void unknownEmailsLockTheSameWay() {
    // Otherwise a 429 would reveal which emails are registered.
    ApiClient prober = new ApiClient(port, "203.0.113.8");
    String email = "nobody-" + UUID.randomUUID() + "@example.com";
    for (int i = 0; i < 5; i++) {
      assertThat(prober.login(email, "wrong-password-" + i).status()).isEqualTo(401);
    }
    assertThat(prober.login(email, "wrong-password-5").status()).isEqualTo(429);
  }

  @Test
  void spoofedForwardedForDoesNotDodgeTheLockout() {
    // A client may send its own X-Forwarded-For; the load balancer appends the real address,
    // and
    // the backend takes the rightmost untrusted entry.
    String email = "spoof-" + UUID.randomUUID() + "@example.com";
    for (int i = 0; i < 5; i++) {
      ApiClient attacker = new ApiClient(port, "192.0.2." + i + ", 203.0.113.9");
      assertThat(attacker.login(email, "wrong-password-" + i).status()).isEqualTo(401);
    }
    assertThat(new ApiClient(port, "203.0.113.9").login(email, "x-x-x-x-x-x").status())
        .isEqualTo(429);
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
