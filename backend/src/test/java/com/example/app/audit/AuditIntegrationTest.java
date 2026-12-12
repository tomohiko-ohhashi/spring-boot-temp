package com.example.app.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

@IntegrationTest
class AuditIntegrationTest {

  private static final String PASSWORD = "correct-horse-battery";

  @Value("${local.server.port}")
  int port;

  @Autowired JdbcTemplate jdbc;
  @Autowired AuditLog audit;
  @Autowired MeterRegistry meters;

  @Test
  void loginsAndFailedLoginsAreRecordedWithWhereTheyCameFrom() {
    String email = newEmail();
    ApiClient client = new ApiClient(port, "203.0.113.9");
    register(client, email);
    assertThat(new ApiClient(port, "203.0.113.9").login(email, "wrong-password-1").status())
        .isEqualTo(401);

    JsonNode events = admin().get(auditPath("?email=" + email)).json().get("items");
    assertThat(events)
        .extracting(e -> e.get("action").asString())
        .containsExactly("LOGIN_FAILED", "LOGIN", "ACCOUNT_CREATED"); // newest first
    JsonNode failed = events.get(0);
    assertThat(failed.get("actorId").isNull()).isTrue();
    assertThat(failed.get("actorEmail").asString()).isEqualTo(email);
    assertThat(failed.get("clientIp").asString()).isEqualTo("203.0.113.9");
    assertThat(failed.get("details").get("reason").asString()).isEqualTo("wrong-password");
    assertThat(events.get(1).get("details").get("method").asString()).isEqualTo("password");
    assertThat(events.get(1).get("actorId").asString()).isNotBlank();
  }

  @Test
  void anAdminsChangeIsRecordedAgainstTheUserItWasDoneTo() {
    ApiClient user = new ApiClient(port);
    String id = register(user, newEmail()).get(ApiPaths.AUTH_ME).json().get("id").asString();
    ApiClient admin = admin();
    assertThat(
            admin
                .put(ApiPaths.ADMIN_USER_ROLE.replace("{id}", id), Map.of("role", "SUPPORT"))
                .status())
        .isEqualTo(200);

    JsonNode events = admin.get(auditPath("?user=" + id + "&action=USER_ROLE_CHANGED")).json();
    assertThat(events.get("items")).hasSize(1);
    JsonNode change = events.get("items").get(0);
    assertThat(change.get("actorEmail").asString()).isEqualTo("admin@example.com");
    assertThat(change.get("targetType").asString()).isEqualTo("user");
    assertThat(change.get("targetId").asString()).isEqualTo(id);
    assertThat(change.get("details").get("from").asString()).isEqualTo("USER");
    assertThat(change.get("details").get("to").asString()).isEqualTo("SUPPORT");

    // "Everything about this user" also has what they did themselves.
    assertThat(admin.get(auditPath("?user=" + id)).json().get("items"))
        .extracting(e -> e.get("action").asString())
        .contains("USER_ROLE_CHANGED", "LOGIN", "ACCOUNT_CREATED");
  }

  @Test
  void eventsAreCountedAsAMetric() {
    double before = failedLogins();
    assertThat(new ApiClient(port).login(newEmail(), "wrong-password-1").status()).isEqualTo(401);
    assertThat(failedLogins()).isEqualTo(before + 1);
  }

  private double failedLogins() {
    return meters.counter(AuditLog.METRIC, "action", "LOGIN_FAILED").count();
  }

  @Test
  void pagesContinueWithTheCursor() {
    ApiClient admin = admin();
    JsonNode first = admin.get(auditPath("?size=1")).json();
    assertThat(first.get("items")).hasSize(1);
    String cursor = first.get("nextCursor").asString();
    JsonNode second = admin.get(auditPath("?size=1&cursor=" + cursor)).json();
    assertThat(second.get("items").get(0).get("id").asString())
        .isNotEqualTo(first.get("items").get(0).get("id").asString());
  }

  @Test
  void onlyThoseWithAuditReadMaySeeIt() {
    assertThat(login("user@example.com", "user-password").get(auditPath("")).status())
        .isEqualTo(403);
    assertThat(login("support@example.com", "support-password").get(auditPath("")).status())
        .isEqualTo(403);
  }

  @Test
  void eventsCannotBeChangedAfterwards() {
    audit.event(AuditAction.NOTICE_SENT).actor(null, "someone@example.com").record();
    assertThatThrownBy(() ->
            jdbc.update(
                "UPDATE audit_events SET actor_email = 'nobody@example.com'"
                    + " WHERE actor_email = 'someone@example.com'"))
        .hasMessageContaining("audit_events rows cannot be changed");
  }

  @Test
  void oldEventsExpire() {
    UUID old = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO audit_events (id, occurred_at, action) VALUES (?, now() - interval '401"
            + " days', 'LOGIN')",
        old);
    audit.deleteOldEvents();
    assertThat(
            jdbc.queryForObject("SELECT count(*) FROM audit_events WHERE id = ?", Long.class, old))
        .isZero();
  }

  private ApiClient admin() {
    return login("admin@example.com", "admin-password");
  }

  private ApiClient login(String email, String password) {
    ApiClient client = new ApiClient(port);
    assertThat(client.login(email, password).status()).isEqualTo(200);
    return client;
  }

  private static ApiClient register(ApiClient client, String email) {
    var response =
        client.post(
            ApiPaths.AUTH_REGISTER,
            Map.of(
                "email",
                email,
                "password",
                PASSWORD,
                "displayName",
                "Audit Test",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }

  private static String auditPath(String query) {
    return ApiPaths.ADMIN_AUDIT_EVENTS + query;
  }

  private static String newEmail() {
    return "audit-" + UUID.randomUUID() + "@example.com";
  }
}
